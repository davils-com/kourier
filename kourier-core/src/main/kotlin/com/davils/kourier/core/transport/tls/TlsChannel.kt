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

package com.davils.kourier.core.transport.tls

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.core.transport.TlsException
import com.davils.kourier.core.transport.channel.ByteChannel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLEngineResult
import javax.net.ssl.SSLEngineResult.HandshakeStatus
import javax.net.ssl.SSLException

internal class TlsChannel(
    private val plain: ByteChannel,
    private val engine: SSLEngine,
    private val tasks: CoroutineDispatcher,
) : ByteChannel {
    private var incoming: ByteBuffer = ByteBuffer.allocate(engine.session.packetBufferSize)

    private var outgoing: ByteBuffer = ByteBuffer.allocate(engine.session.packetBufferSize)

    private var application: ByteBuffer = ByteBuffer.allocate(engine.session.applicationBufferSize).flip()

    private val reading: Mutex = Mutex()

    private val writing: Mutex = Mutex()

    override val isSecure: Boolean get() = true

    suspend fun handshake() {
        guarded { engine.beginHandshake() }
        var isDone = false
        while (!isDone) {
            isDone = stepped()
        }
    }

    override suspend fun read(target: ByteBuffer): Int = reading.withLock {
        while (!application.hasRemaining()) {
            if (!unwrapped()) return@withLock END_OF_STREAM
            settle()
        }
        val count = minOf(a = application.remaining(), b = target.remaining())
        val slice = application.slice(application.position(), count)
        target.put(slice)
        application.position(application.position() + count)
        count
    }

    override suspend fun write(source: ByteBuffer) {
        writing.withLock {
            while (source.hasRemaining()) {
                wrapped(source)
            }
        }
        settle()
    }

    override fun close() {
        val _ = runCatching { engine.closeOutbound() }
        plain.close()
    }

    private suspend fun stepped(): Boolean {
        val status: HandshakeStatus = engine.handshakeStatus
        when (status) {
            HandshakeStatus.NEED_WRAP -> wrapped(EMPTY)
            HandshakeStatus.NEED_UNWRAP, HandshakeStatus.NEED_UNWRAP_AGAIN -> handshakeRead()
            HandshakeStatus.NEED_TASK -> delegated()
            HandshakeStatus.FINISHED, HandshakeStatus.NOT_HANDSHAKING -> return true
        }
        return false
    }

    private suspend fun handshakeRead() {
        if (unwrapped()) return
        throw TlsException(TlsFailure.Closed)
    }

    private suspend fun settle() {
        val status = engine.handshakeStatus
        if (status == HandshakeStatus.NEED_TASK) delegated()
        if (engine.handshakeStatus != HandshakeStatus.NEED_WRAP) return
        writing.withLock { wrapped(EMPTY) }
    }

    private suspend fun delegated() {
        withContext(tasks) {
            val pending = generateSequence { engine.delegatedTask }
            pending.forEach { task -> task.run() }
        }
    }

    private suspend fun unwrapped(): Boolean {
        incoming.flip()
        application.compact()
        val result = try {
            guarded { engine.unwrap(incoming, application) }
        } finally {
            incoming.compact()
            application.flip()
        }
        val status: SSLEngineResult.Status = result.status
        return when (status) {
            SSLEngineResult.Status.OK -> true
            SSLEngineResult.Status.BUFFER_UNDERFLOW -> received()
            SSLEngineResult.Status.BUFFER_OVERFLOW -> enlargedApplication()
            SSLEngineResult.Status.CLOSED -> false
        }
    }

    private suspend fun received(): Boolean {
        val needed = engine.session.packetBufferSize
        if (incoming.capacity() < needed || !incoming.hasRemaining()) incoming = enlarged(incoming, needed)
        return plain.read(incoming) >= 0
    }

    private fun enlargedApplication(): Boolean {
        application.compact()
        application = enlarged(application, engine.session.applicationBufferSize)
        application.flip()
        return true
    }

    private suspend fun wrapped(source: ByteBuffer) {
        outgoing.clear()
        val result = guarded { engine.wrap(source, outgoing) }
        val status: SSLEngineResult.Status = result.status
        when (status) {
            SSLEngineResult.Status.OK -> flushed()
            SSLEngineResult.Status.BUFFER_OVERFLOW -> outgoing = ByteBuffer.allocate(grown(outgoing.capacity()))
            SSLEngineResult.Status.BUFFER_UNDERFLOW, SSLEngineResult.Status.CLOSED -> closed()
        }
    }

    private suspend fun flushed() {
        outgoing.flip()
        plain.write(outgoing)
    }

    private suspend fun closed(): Nothing {
        flushed()
        throw TlsException(TlsFailure.Closed)
    }

    private fun grown(capacity: Int): Int = maxOf(a = capacity * 2, b = engine.session.packetBufferSize)

    private fun enlarged(buffer: ByteBuffer, needed: Int): ByteBuffer {
        val capacity = maxOf(a = needed, b = buffer.capacity() * 2, c = buffer.position() + needed)
        val larger = ByteBuffer.allocate(capacity)
        buffer.flip()
        larger.put(buffer)
        return larger
    }

    private inline fun <T> guarded(block: () -> T): T = try {
        block()
    } catch (failure: SSLException) {
        throw TlsException(TlsFailures.of(failure), failure)
    }

    private companion object {
        private const val END_OF_STREAM: Int = -1
        private val EMPTY: ByteBuffer = ByteBuffer.allocate(0)
    }
}
