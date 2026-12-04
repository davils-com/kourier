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

@file:OptIn(DavilsInternal::class)

package com.davils.kourier.smtp.protocol

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.transport.MailConnection
import kotlin.time.Duration

internal class SmtpConversation(private val connection: MailConnection, private val commandTimeout: Duration) {
    val isSecure: Boolean get() = connection.isSecure

    suspend fun command(line: String): SmtpReply {
        send(listOf(line))
        return reply()
    }

    suspend fun send(lines: List<String>) {
        connection.write(lines.joinToString(separator = "") { line -> line + CRLF }.encodeToByteArray())
    }

    suspend fun write(bytes: ByteArray) {
        connection.write(bytes)
    }

    suspend fun reply(timeout: Duration = commandTimeout): SmtpReply {
        val lines = mutableListOf<String>()
        do {
            val bytes = connection.readLine(timeout, MAX_LINE) ?: throw SmtpProtocolException(CLOSED)
            val line = bytes.decodeToString()
            lines += line
            if (lines.size > MAX_LINES) throw SmtpProtocolException("The server sent too many reply lines")
        } while (!ReplyLines.isLast(line))
        return ReplyLines.parse(lines)
    }

    suspend fun upgradeToTls() {
        connection.upgradeToTls()
    }

    fun close() {
        connection.close()
    }

    private companion object {
        private const val CRLF: String = "\r\n"
        private const val MAX_LINES: Int = 128
        private const val MAX_LINE: Int = 4096
        private const val CLOSED: String = "The server closed the connection"
    }
}
