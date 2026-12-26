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

package com.davils.kourier.core.transport

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.core.security.mailTls
import com.davils.kourier.core.transport.fixture.LoopbackServer
import com.davils.kourier.core.transport.fixture.lines
import com.davils.kourier.core.transport.fixture.send
import com.davils.kourier.testing.tls.TestTls
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.tls.TlsContext
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val HOST: String = "localhost"
private const val READY: String = "* OK"
private const val READY_LINE: String = "$READY\r\n"
private const val MAX_LINE: Int = 1024
private const val LITERAL_SIZE: Int = 12
private const val PATIENCE_SECONDS: Long = 5L
private const val CONNECTIONS: Int = 32
private const val LARGE_PAYLOAD: Int = 100_000
private const val SHORT_LITERAL: Int = 5

private fun transport(port: Int, security: MailSecurity = MailSecurity.None, tls: TlsContext? = null) =
    SocketTransport(MailEndpoint(host = HOST, port = port, security = security, tls = tls), connectTimeout = 5.seconds)

class SocketTransportTest : FunSpec({
    context("plain connections") {
        test("read lines without their line ends and write bytes") {
            LoopbackServer { socket ->
                socket.send("220 ready\r\nsecond\n")
                socket.send(socket.lines().readLine() + "\r\n")
            }.use { server ->
                val connection = transport(server.port).connect()

                connection.isSecure.shouldBeFalse()
                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe "220 ready"
                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe "second"
                connection.write("echo\r\n".toByteArray())
                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe "echo"
                connection.close()
            }
        }

        test("return null when the server closes between lines") {
            LoopbackServer { socket -> socket.send("bye\r\n") }.use { server ->
                val connection = transport(server.port).connect()

                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe "bye"
                connection.readLine(1.seconds, MAX_LINE).shouldBeNull()
            }
        }

        test("refuse a line the server cuts off") {
            LoopbackServer { socket -> socket.send("half") }.use { server ->
                val connection = transport(server.port).connect()

                shouldThrow<MailProtocolException> { connection.readLine(1.seconds, MAX_LINE) }
            }
        }

        test("refuse a line that is longer than allowed without quoting it") {
            LoopbackServer { socket -> socket.send("x".repeat(MAX_LINE * 2) + "\r\n") }.use { server ->
                val connection = transport(server.port).connect()

                val failure = shouldThrow<MailProtocolException> { connection.readLine(1.seconds, MAX_LINE) }
                failure.message shouldBe "The server sent a line that is too long"
            }
        }

        test("read literals of an exact size across lines") {
            LoopbackServer { socket -> socket.send("12345\r\n67890tail\r\n") }.use { server ->
                val connection = transport(server.port).connect()

                connection.readBytes(LITERAL_SIZE, 1.seconds).decodeToString() shouldBe "12345\r\n67890"
                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe "tail"
            }
        }

        test("refuse a literal the server cuts off") {
            LoopbackServer { socket -> socket.send("123") }.use { server ->
                val connection = transport(server.port).connect()

                shouldThrow<MailProtocolException> { connection.readBytes(LITERAL_SIZE, 1.seconds) }
            }
        }
    }

    context("timeouts") {
        test("fail a read that takes too long and close the connection") {
            val release = CountDownLatch(1)
            LoopbackServer { _ -> release.await(PATIENCE_SECONDS, TimeUnit.SECONDS) }.use { server ->
                val connection = transport(server.port).connect()

                shouldThrow<SocketTimeoutException> { connection.readLine(100.milliseconds, MAX_LINE) }
                shouldThrow<IOException> { connection.write("late\r\n".toByteArray()) }
                release.countDown()
            }
        }

        test("wait for data without losing what arrives after the wait timed out") {
            val release = CountDownLatch(1)
            LoopbackServer { socket ->
                release.await(PATIENCE_SECONDS, TimeUnit.SECONDS)
                socket.send("* 3 EXISTS\r\n")
                socket.lines().readLine()
            }.use { server ->
                val connection = transport(server.port).connect()

                connection.awaitReadable(100.milliseconds).shouldBeFalse()
                release.countDown()
                connection.awaitReadable(5.seconds).shouldBeTrue()
                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe "* 3 EXISTS"
                connection.close()
            }
        }

        test("fail to connect to a port nobody listens on") {
            val port = LoopbackServer { _ -> }.use { server -> server.port }

            shouldThrow<IOException> { transport(port).connect() }
        }
    }

    context("tls") {
        test("speak implicit tls from the first byte") {
            val pki = TestTls.create()
            LoopbackServer(pki.server.serverSocketFactory()) { socket ->
                socket.send("* OK secured\r\n")
                socket.send(socket.lines().readLine() + "\r\n")
            }.use { server ->
                val connection = transport(server.port, MailSecurity.Implicit, pki.client).connect()

                connection.isSecure.shouldBeTrue()
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "* OK secured"
                connection.write("ping\r\n".toByteArray())
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "ping"
                connection.close()
            }
        }

        test("upgrade a plain connection with starttls") {
            val pki = TestTls.create()
            LoopbackServer { plain ->
                plain.send("220 ready\r\n")
                plain.lines().readLine()
                plain.send("220 go ahead\r\n")
                pki.server.startTlsServer(plain).use { secured ->
                    secured.send("250 secured\r\n")
                    secured.send(secured.lines().readLine() + "\r\n")
                }
            }.use { server ->
                val connection = transport(server.port, MailSecurity.StartTls, pki.client).connect()

                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "220 ready"
                connection.write("STARTTLS\r\n".toByteArray())
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "220 go ahead"
                connection.upgradeToTls()
                connection.isSecure.shouldBeTrue()
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "250 secured"
                connection.write("EHLO\r\n".toByteArray())
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "EHLO"
            }
        }

        test("refuse to upgrade when the server injected bytes before the handshake") {
            val pki = TestTls.create()
            LoopbackServer { plain ->
                plain.lines().readLine()
                plain.send("220 go ahead\r\n250 injected\r\n")
                plain.lines().readLine()
            }.use { server ->
                val connection = transport(server.port, MailSecurity.StartTls, pki.client).connect()

                connection.write("STARTTLS\r\n".toByteArray())
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "220 go ahead"
                shouldThrow<MailProtocolException> { connection.upgradeToTls() }
            }
        }

        test("refuse a server whose certificate nobody trusts") {
            val pki = TestTls.create()
            LoopbackServer(pki.server.serverSocketFactory()) { socket -> socket.send(READY_LINE) }.use { server ->
                val failure = shouldThrow<TlsException> {
                    transport(server.port, MailSecurity.Implicit, mailTls(Crypto())).connect()
                }

                failure.failure shouldBe TlsFailure.Untrusted
            }
        }

        test("follow the anchors that are rotated in the context without a new transport") {
            val pki = TestTls.create()
            val tls = TestTls.create().client
            LoopbackServer(pki.server.serverSocketFactory()) { socket -> socket.send(READY_LINE) }.use { server ->
                val transport = transport(server.port, MailSecurity.Implicit, tls)
                val refused = shouldThrow<TlsException> { transport.connect() }

                tls.rotate(anchors = pki.client.configuration.trust.anchors)
                val connection = transport.connect()

                refused.failure shouldBe TlsFailure.Untrusted
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe READY
                connection.close()
            }
        }

        test("refuse a server whose certificate names another host") {
            val pki = TestTls.create(hosts = listOf("mail.example"), addresses = emptyList())
            LoopbackServer(pki.server.serverSocketFactory()) { socket -> socket.send(READY_LINE) }.use { server ->
                val failure = shouldThrow<TlsException> {
                    transport(server.port, MailSecurity.Implicit, pki.client).connect()
                }

                failure.failure.shouldBeInstanceOf<TlsFailure>()
                failure.failure shouldBe TlsFailure.HostnameMismatch
            }
        }
    }

    context("tls transfers") {
        test("carry payloads larger than a record in both directions") {
            val pki = TestTls.create()
            val payload = "x".repeat(LARGE_PAYLOAD)
            LoopbackServer(pki.server.serverSocketFactory()) { socket ->
                val received = socket.lines().readLine()
                socket.send(received + "\r\n")
            }.use { server ->
                val connection = transport(server.port, MailSecurity.Implicit, pki.client).connect()

                connection.write((payload + "\r\n").toByteArray())
                val echoed = connection.readLine(5.seconds, LARGE_PAYLOAD * 2)

                echoed?.size shouldBe LARGE_PAYLOAD
                connection.close()
            }
        }

        test("end at the close of the server") {
            val pki = TestTls.create()
            LoopbackServer(pki.server.serverSocketFactory()) { socket -> socket.send("bye\r\n") }.use { server ->
                val connection = transport(server.port, MailSecurity.Implicit, pki.client).connect()

                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "bye"
                connection.readLine(5.seconds, MAX_LINE).shouldBeNull()
            }
        }

        test("fail a handshake the server cuts off") {
            val pki = TestTls.create()
            LoopbackServer { socket -> socket.getInputStream().read() }.use { server ->
                shouldThrow<IOException> { transport(server.port, MailSecurity.Implicit, pki.client).connect() }
            }
        }

        test("refuse to upgrade without a tls context") {
            LoopbackServer { socket -> socket.lines().readLine() }.use { server ->
                val connection = transport(server.port, MailSecurity.StartTls, tls = null).connect()

                shouldThrow<IOException> { connection.upgradeToTls() }
                connection.close()
            }
        }
    }

    context("buffered data") {
        test("is read before anything else and ends empty lines") {
            LoopbackServer { socket ->
                socket.send("first\r\n\n12345")
                socket.lines().readLine()
            }.use { server ->
                val connection = transport(server.port).connect()

                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe "first"
                connection.awaitReadable(1.seconds) shouldBe true
                connection.readLine(1.seconds, MAX_LINE)?.decodeToString() shouldBe ""
                connection.readBytes(SHORT_LITERAL, 1.seconds).decodeToString() shouldBe "12345"
                connection.close()
            }
        }

        test("survives a wait that timed out and serves its read afterwards") {
            val release = CountDownLatch(1)
            LoopbackServer { socket ->
                release.await(PATIENCE_SECONDS, TimeUnit.SECONDS)
                socket.send("later\r\n")
            }.use { server ->
                val connection = transport(server.port).connect()

                connection.awaitReadable(50.milliseconds) shouldBe false
                release.countDown()
                connection.readLine(5.seconds, MAX_LINE)?.decodeToString() shouldBe "later"
                connection.close()
            }
        }

        test("refuses to upgrade while a read waits") {
            val pki = TestTls.create()
            LoopbackServer { socket -> socket.lines().readLine() }.use { server ->
                val connection = transport(server.port, MailSecurity.StartTls, pki.client).connect()

                connection.awaitReadable(50.milliseconds) shouldBe false
                shouldThrow<MailProtocolException> { connection.upgradeToTls() }
            }
        }
    }

    context("the endpoint") {
        test("renders without its tls context") {
            MailEndpoint(host = HOST, port = 1, security = MailSecurity.Implicit, tls = null).toString() shouldBe
                "MailEndpoint(localhost:1, Implicit)"
            transport(1).toString() shouldBe "SocketTransport(MailEndpoint(localhost:1, None))"
        }
    }

    context("concurrency") {
        test("serve many connections at once on a single thread, so nothing ever blocks") {
            val arrived = CountDownLatch(CONNECTIONS)
            LoopbackServer { socket ->
                arrived.countDown()
                arrived.await(PATIENCE_SECONDS, TimeUnit.SECONDS)
                socket.send("hello\r\n")
            }.use { server ->
                val executor = Executors.newSingleThreadExecutor()
                val lines = executor.asCoroutineDispatcher().use { single ->
                    withContext(single) {
                        coroutineScope {
                            val reads = List(CONNECTIONS) {
                                async {
                                    val connection = transport(server.port).connect()
                                    connection.readLine(10.seconds, MAX_LINE)?.decodeToString()
                                }
                            }
                            reads.awaitAll()
                        }
                    }
                }

                lines shouldContainExactly List(CONNECTIONS) { "hello" }
            }
        }
    }
})
