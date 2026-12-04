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
import com.davils.kourier.core.transport.channel.ByteChannel
import com.davils.kourier.core.transport.channel.ClosedChannel
import com.davils.kourier.core.transport.tls.TlsChannel
import com.davils.kourier.core.transport.tls.TlsFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import javax.net.ssl.SSLException
import kotlin.time.Duration

@OptIn(DavilsInternal::class)
internal class ChannelConnection(
    private var channel: ByteChannel,
    private val endpoint: MailEndpoint,
    private val handshakeTimeout: Duration,
    private val tasks: CoroutineDispatcher,
) : MailConnection {
    @Suppress("InjectDispatcher")
    private val reads: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private var buffer: ByteBuffer = ByteBuffer.allocate(BUFFER_SIZE).flip()

    private var pending: Deferred<ByteBuffer>? = null

    override val isSecure: Boolean get() = channel.isSecure

    override suspend fun readLine(timeout: Duration, maxLength: Int): ByteArray? = timed(timeout) { lineOf(maxLength) }

    override suspend fun awaitReadable(timeout: Duration): Boolean {
        if (buffer.hasRemaining()) return true
        val fill = pending ?: started()
        val ready = withTimeoutOrNull(timeout) { guarded { awaited(fill) } }
        ready?.let(::adopted)
        return ready != null
    }

    override suspend fun readBytes(count: Int, timeout: Duration): ByteArray = timed(timeout) {
        val bytes = ByteArray(count)
        var done = 0
        while (done < count) {
            if (!buffer.hasRemaining() && !filled()) throw MailProtocolException(LITERAL_CUT)
            val taken = minOf(a = buffer.remaining(), b = count - done)
            buffer.get(bytes, done, taken)
            done += taken
        }
        bytes
    }

    override suspend fun write(bytes: ByteArray) {
        guarded { channel.write(ByteBuffer.wrap(bytes)) }
    }

    override suspend fun upgradeToTls() {
        val tls = endpoint.tls ?: throw IOException("The endpoint of a connection that is secured has no TLS")
        if (buffer.hasRemaining() || pending != null) {
            close()
            throw MailProtocolException("The server sent data before the TLS handshake")
        }
        val engine = tls.createEngine(endpoint.host, endpoint.port)
        val secured = TlsChannel(plain = channel, engine = engine, tasks = tasks)
        timed(handshakeTimeout) { secured.handshake() }
        channel = secured
    }

    override fun close() {
        val closing = channel
        channel = ClosedChannel
        pending = null
        reads.cancel()
        closing.close()
    }

    private suspend fun lineOf(maxLength: Int): ByteArray? {
        val line = ByteArrayOutputStream()
        var isEnded = false
        while (!isEnded) {
            if (!buffer.hasRemaining() && !filled()) return ended(line)
            isEnded = scanned(line, maxLength)
        }
        return withoutCarriageReturn(line.toByteArray())
    }

    private fun adopted(ready: ByteBuffer) {
        pending = null
        buffer = ready
    }

    private fun scanned(line: ByteArrayOutputStream, maxLength: Int): Boolean {
        while (buffer.hasRemaining()) {
            val next = buffer.get()
            if (next == LINE_FEED) return true
            if (line.size() >= maxLength) throw MailProtocolException("The server sent a line that is too long")
            line.write(next.toInt())
        }
        return false
    }

    private fun ended(line: ByteArrayOutputStream): ByteArray? {
        if (line.size() > 0) throw MailProtocolException("The server closed the connection within a line")
        return null
    }

    private suspend fun filled(): Boolean {
        val fill = pending ?: started()
        adopted(awaited(fill))
        return buffer.hasRemaining()
    }

    @Suppress("SuspendFunSwallowedCancellation")
    private suspend fun awaited(fill: Deferred<ByteBuffer>): ByteBuffer = try {
        fill.await()
    } catch (cancelled: CancellationException) {
        currentCoroutineContext().ensureActive()
        throw IOException("The connection was closed", cancelled)
    }

    private fun started(): Deferred<ByteBuffer> {
        val reading = channel
        val fill = reads.async(start = CoroutineStart.UNDISPATCHED) { readOnce(reading) }
        pending = fill
        return fill
    }

    private suspend fun readOnce(reading: ByteChannel): ByteBuffer {
        val target = ByteBuffer.allocate(BUFFER_SIZE)
        var read = 0
        while (read == 0) {
            read = reading.read(target)
        }
        target.flip()
        return target
    }

    private fun withoutCarriageReturn(line: ByteArray): ByteArray {
        if (line.lastOrNull() != CARRIAGE_RETURN) return line
        return line.copyOf(line.size - 1)
    }

    private suspend fun <T> timed(timeout: Duration, block: suspend () -> T): T {
        val outcome = withTimeoutOrNull(timeout) { Completed(guarded { block() }) }
        if (outcome != null) return outcome.value
        close()
        throw SocketTimeoutException("The server did not answer in time")
    }

    private suspend fun <T> guarded(block: suspend () -> T): T = try {
        block()
    } catch (failure: TlsException) {
        throw failure
    } catch (failure: SSLException) {
        throw TlsException(TlsFailures.of(failure), failure)
    }

    private class Completed<T>(val value: T)

    private companion object {
        private const val BUFFER_SIZE: Int = 16_384
        private const val LINE_FEED: Byte = '\n'.code.toByte()
        private const val CARRIAGE_RETURN: Byte = '\r'.code.toByte()
        private const val LITERAL_CUT: String = "The server closed the connection within a literal"
    }
}
