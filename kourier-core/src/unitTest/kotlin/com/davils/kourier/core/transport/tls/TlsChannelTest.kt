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
import com.davils.kourier.core.transport.tls.fixture.MemoryChannel
import com.davils.kourier.core.transport.tls.fixture.ScriptedEngine
import com.davils.kourier.core.transport.tls.fixture.StubSession
import com.davils.kourier.core.transport.tls.fixture.copying
import com.davils.kourier.core.transport.tls.fixture.resultOf
import com.davils.kourier.core.transport.tls.fixture.status
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.nio.ByteBuffer
import javax.net.ssl.SSLEngineResult.HandshakeStatus
import javax.net.ssl.SSLEngineResult.Status
import javax.net.ssl.SSLException

private const val PACKET: Int = 16
private const val APPLICATION: Int = 4
private const val TARGET: Int = 64
private const val ANSWER: String = "w"

@Suppress("InjectDispatcher")
private val tasks: CoroutineDispatcher = Dispatchers.Unconfined

private fun engine(
    session: StubSession = StubSession(
        packetSize = PACKET,
        applicationSize = APPLICATION,
    ),
): ScriptedEngine = ScriptedEngine(session)

private fun ScriptedEngine.answering(next: HandshakeStatus) {
    wraps.addLast { _, target ->
        target.put(ANSWER.toByteArray())
        status = next
        resultOf(status = Status.OK, produced = ANSWER.length)
    }
}

private suspend fun TlsChannel.readText(): String {
    val target = ByteBuffer.allocate(TARGET)
    val count = read(target)
    return target.array().decodeToString(endIndex = count)
}

class TlsChannelTest : FunSpec({
    context("reading") {
        test("runs delegated tasks and answers what the server sent after the handshake") {
            val engine = engine()
            val plain = MemoryChannel("ab".toByteArray())
            engine.unwraps.addLast(status(Status.BUFFER_UNDERFLOW))
            engine.unwraps.addLast { source, target ->
                engine.status = HandshakeStatus.NEED_TASK
                copying().invoke(source, target)
            }
            engine.tasks.addLast(Runnable { engine.status = HandshakeStatus.NEED_WRAP })
            engine.answering(HandshakeStatus.NOT_HANDSHAKING)
            val channel = TlsChannel(plain = plain, engine = engine, tasks = tasks)

            channel.readText() shouldBe "ab"
            plain.written.decodeToString() shouldBe ANSWER
            channel.isSecure.shouldBeTrue()
        }

        test("grows its buffers when a record does not fit") {
            val engine = engine()
            val input = "x".repeat(PACKET + 4)
            engine.unwraps.addLast(status(Status.BUFFER_UNDERFLOW))
            engine.unwraps.addLast(status(Status.BUFFER_UNDERFLOW))
            engine.unwraps.addLast(status(Status.BUFFER_OVERFLOW))
            repeat(times = input.length) { engine.unwraps.addLast(copying()) }
            val channel = TlsChannel(plain = MemoryChannel(input.toByteArray()), engine = engine, tasks = tasks)

            val first = channel.readText()
            val second = channel.readText()
            val third = channel.readText()

            first + second + third shouldBe input
        }

        test("grows its input buffer when the session needs larger packets") {
            val session = StubSession(packetSize = PACKET, applicationSize = APPLICATION)
            val engine = engine(session)
            engine.unwraps.addLast { _, _ ->
                session.packetSize = PACKET * 2
                resultOf(Status.BUFFER_UNDERFLOW)
            }
            engine.unwraps.addLast(copying())
            val channel = TlsChannel(plain = MemoryChannel("ok".toByteArray()), engine = engine, tasks = tasks)

            channel.readText() shouldBe "ok"
        }

        test("ends at the close of the server") {
            val engine = engine()
            engine.unwraps.addLast(status(Status.CLOSED))
            val channel = TlsChannel(plain = MemoryChannel(), engine = engine, tasks = tasks)

            channel.read(ByteBuffer.allocate(TARGET)) shouldBe -1
        }

        test("translates a failure of the engine") {
            val engine = engine()
            engine.unwraps.addLast { _, _ -> throw SSLException("bad record") }
            val channel = TlsChannel(plain = MemoryChannel(), engine = engine, tasks = tasks)

            val failure = shouldThrow<TlsException> { channel.read(ByteBuffer.allocate(TARGET)) }
            failure.failure shouldBe TlsFailure.Refused
        }
    }

    context("writing") {
        test("grows its buffer when a record does not fit") {
            val engine = engine()
            engine.wraps.addLast(status(Status.BUFFER_OVERFLOW))
            engine.wraps.addLast(copying())
            val plain = MemoryChannel()
            val channel = TlsChannel(plain = plain, engine = engine, tasks = tasks)

            channel.write(ByteBuffer.wrap("out".toByteArray()))

            plain.written.decodeToString() shouldBe "out"
        }

        test("fails when the engine has nothing to wrap") {
            val engine = engine()
            engine.wraps.addLast(status(Status.BUFFER_UNDERFLOW))
            val channel = TlsChannel(plain = MemoryChannel(), engine = engine, tasks = tasks)

            shouldThrow<TlsException> { channel.write(ByteBuffer.wrap("late".toByteArray())) }
        }

        test("fails once the engine is closed") {
            val engine = engine()
            engine.wraps.addLast(status(Status.CLOSED))
            val channel = TlsChannel(plain = MemoryChannel(), engine = engine, tasks = tasks)

            val failure = shouldThrow<TlsException> { channel.write(ByteBuffer.wrap("late".toByteArray())) }
            failure.failure shouldBe TlsFailure.Closed
        }
    }

    context("the handshake") {
        test("wraps, runs tasks and finishes") {
            val engine = engine()
            engine.status = HandshakeStatus.NEED_WRAP
            engine.answering(HandshakeStatus.NEED_TASK)
            engine.tasks.addLast(Runnable { engine.status = HandshakeStatus.FINISHED })
            val plain = MemoryChannel()
            val channel = TlsChannel(plain = plain, engine = engine, tasks = tasks)

            channel.handshake()

            plain.written.decodeToString() shouldBe ANSWER
        }

        test("reads again when the engine asks for it") {
            val engine = engine()
            engine.status = HandshakeStatus.NEED_UNWRAP_AGAIN
            engine.unwraps.addLast { source, target ->
                engine.status = HandshakeStatus.NOT_HANDSHAKING
                copying().invoke(source, target)
            }
            val channel = TlsChannel(plain = MemoryChannel(), engine = engine, tasks = tasks)

            channel.handshake()

            engine.unwraps.size shouldBe 0
        }

        test("fails when the server closes the connection") {
            val engine = engine()
            engine.status = HandshakeStatus.NEED_UNWRAP
            engine.unwraps.addLast(status(Status.BUFFER_UNDERFLOW))
            val channel = TlsChannel(plain = MemoryChannel(), engine = engine, tasks = tasks)

            val failure = shouldThrow<TlsException> { channel.handshake() }
            failure.failure shouldBe TlsFailure.Closed
        }
    }

    context("closing") {
        test("closes the engine and the plain channel") {
            val engine = engine()
            val plain = MemoryChannel()

            TlsChannel(plain = plain, engine = engine, tasks = tasks).close()

            engine.isOutboundClosed.shouldBeTrue()
            plain.isClosed.shouldBeTrue()
        }
    }
})
