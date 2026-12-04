/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kourier.core.transport

import com.davils.kore.core.annotation.DavilsInternal
import kotlin.time.Duration

/**
 * A connection to a mail server that reads lines and literals and writes bytes, all without blocking a thread.
 *
 * A connection serves one conversation: reads must not overlap other reads and writes must not overlap other writes.
 * A read that exceeds its timeout fails with [java.net.SocketTimeoutException] and leaves the connection closed.
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @since 1.0.0
 */
@DavilsInternal
public interface MailConnection {
    /**
     * Whether the connection is protected by TLS.
     *
     * @since 1.0.0
     */
    public val isSecure: Boolean

    /**
     * Reads the next line, without its line feed and an optional carriage return before it.
     *
     * @param timeout how long the whole line may take.
     * @param maxLength the most bytes the line may hold.
     * @return the line, or null if the server closed the connection between lines.
     * @throws MailProtocolException if the line is longer than [maxLength] or the server closed the connection within
     *   it.
     * @throws java.io.IOException if the connection fails, times out or is closed.
     * @since 1.0.0
     */
    public suspend fun readLine(timeout: Duration, maxLength: Int): ByteArray?

    /**
     * Waits until the server sent something to read or the connection ended, without consuming anything.
     *
     * Unlike the reads, a timeout here leaves the connection open and loses nothing; it serves waits of unknown
     * length, such as IMAP IDLE.
     *
     * @param timeout how long to wait.
     * @return true if a read would not wait, false if [timeout] passed first.
     * @throws java.io.IOException if the connection fails or is closed.
     * @since 1.0.0
     */
    public suspend fun awaitReadable(timeout: Duration): Boolean

    /**
     * Reads exactly [count] bytes.
     *
     * @param count how many bytes to read; not negative.
     * @param timeout how long all bytes may take.
     * @return the bytes.
     * @throws MailProtocolException if the server closed the connection before [count] bytes arrived.
     * @throws java.io.IOException if the connection fails, times out or is closed.
     * @since 1.0.0
     */
    public suspend fun readBytes(count: Int, timeout: Duration): ByteArray

    /**
     * Writes all [bytes] and returns once they were handed to the operating system.
     *
     * @param bytes the bytes to write.
     * @throws java.io.IOException if the connection fails or is closed.
     * @since 1.0.0
     */
    public suspend fun write(bytes: ByteArray)

    /**
     * Upgrades the connection to TLS, as after STARTTLS.
     *
     * Bytes the server sent before the handshake are a sign of an injection attack: the upgrade then fails and the
     * connection is closed.
     *
     * @throws MailProtocolException if the server sent bytes that were not read before the upgrade.
     * @throws TlsException if the handshake fails.
     * @throws java.io.IOException if the connection fails or is closed.
     * @since 1.0.0
     */
    public suspend fun upgradeToTls()

    /**
     * Closes the connection at once; a read or write in flight fails. Closing twice does nothing.
     *
     * @since 1.0.0
     */
    public fun close()
}
