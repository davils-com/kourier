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

package com.davils.kourier.smtp.session

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.core.transport.TlsException
import com.davils.kourier.smtp.fixture.CREDENTIALS
import com.davils.kourier.smtp.fixture.FakeSmtpServer
import com.davils.kourier.smtp.fixture.openerOf
import com.davils.kourier.smtp.fixture.sourceOf
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.protocol.SmtpProtocolException
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException

private const val EHLO: String = "EHLO"
private const val STARTTLS: String = "STARTTLS"
private const val AUTH: String = "AUTH"

private suspend fun openingOf(
    server: FakeSmtpServer,
    security: MailSecurity = MailSecurity.StartTls,
    source: CredentialsSource? = sourceOf(CredentialsProvider.of(CREDENTIALS)),
): SessionOpening = openerOf(server, security, source).open()

private suspend fun failureOf(server: FakeSmtpServer): SmtpFailure {
    val opening = openingOf(server)
    return opening.shouldBeInstanceOf<SessionOpening.Failed>().failure
}

@OptIn(DavilsInternal::class)
class SessionOpenerTest : FunSpec({
    context("a successful handshake") {
        test("greets, secures, greets again and authenticates") {
            val server = FakeSmtpServer()

            openingOf(server).shouldBeInstanceOf<SessionOpening.Opened>()
            server.commands.map { command -> command.substringBefore(' ') } shouldContainExactly
                listOf(EHLO, STARTTLS, EHLO, AUTH)
        }

        test("skips tls and authentication when neither is asked for") {
            val server = FakeSmtpServer()

            openingOf(server, MailSecurity.None, source = null).shouldBeInstanceOf<SessionOpening.Opened>()
            server.commands shouldContainExactly listOf("EHLO localhost")
        }

        test("falls back to a basic greeting for an old server") {
            val server = FakeSmtpServer()
            server.reply(EHLO, "502 5.5.1 unknown")

            openingOf(server, MailSecurity.Implicit, source = null).shouldBeInstanceOf<SessionOpening.Opened>()
            server.commands shouldContainExactly listOf("EHLO localhost", "HELO localhost")
        }
    }

    context("a refused handshake") {
        test("reports a server that is not ready and quits") {
            val server = FakeSmtpServer()
            server.greeting = "421 4.3.2 busy"

            failureOf(server).shouldBeInstanceOf<SmtpFailure.ServiceUnavailable>().isTransient shouldBe true
            server.commands shouldContainExactly listOf("QUIT")
            server.closings shouldBe 1
        }

        test("reports a refused greeting") {
            val server = FakeSmtpServer()
            server.reply(EHLO, "554 5.7.1 go away")

            failureOf(server).shouldBeInstanceOf<SmtpFailure.ServiceUnavailable>().isTransient shouldBe false
        }

        test("reports a refused basic greeting") {
            val server = FakeSmtpServer()
            server.reply(EHLO, "500 5.5.2 unknown")
            server.reply("HELO", "421 4.3.2 busy")

            failureOf(server).shouldBeInstanceOf<SmtpFailure.ServiceUnavailable>()
        }

        test("reports a server without starttls") {
            val server = FakeSmtpServer()
            server.extensions.remove(STARTTLS)

            failureOf(server) shouldBe SmtpFailure.TlsUnavailable
        }

        test("reports a refused starttls") {
            val server = FakeSmtpServer()
            server.reply(STARTTLS, "454 4.7.0 tls not available")

            failureOf(server) shouldBe SmtpFailure.TlsUnavailable
        }

        test("reports a failed tls handshake") {
            val server = FakeSmtpServer()
            val untrusted = TlsFailure.Untrusted
            server.tlsFailure = TlsException(untrusted)

            failureOf(server) shouldBe SmtpFailure.TlsFailed(untrusted)
        }

        test("reports refused credentials") {
            val server = FakeSmtpServer()
            server.reply(AUTH, "535 5.7.8 bad credentials")

            failureOf(server).shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>()
        }
    }

    context("a broken connection") {
        test("reports a server that cannot be reached") {
            val server = FakeSmtpServer()
            server.connectFailure = IOException("refused")

            failureOf(server) shouldBe SmtpFailure.ConnectionFailed("refused")
        }

        test("reports a timeout and a tls failure while connecting") {
            val server = FakeSmtpServer()
            server.connectFailure = SocketTimeoutException("slow")

            failureOf(server) shouldBe SmtpFailure.TimedOut("slow")
        }

        test("reports a connection lost during the handshake") {
            val server = FakeSmtpServer()
            server.failures[EHLO] = IOException("reset")

            failureOf(server) shouldBe SmtpFailure.ConnectionLost("reset")
            server.closings shouldBe 1
        }

        test("reports a protocol violation") {
            val server = FakeSmtpServer()
            server.failures[EHLO] = SmtpProtocolException("garbage")

            failureOf(server) shouldBe SmtpFailure.ProtocolViolation("garbage")
        }
    }

    context("a handshake that is cancelled").config(coroutineTestScope = true) {
        test("closes the connection while the provider of the credentials is asked") {
            val server = FakeSmtpServer()
            val opening = backgroundScope.launch {
                openingOf(server, source = sourceOf { awaitCancellation() })
            }
            testScheduler.runCurrent()

            opening.cancelAndJoin()

            server.connections shouldBe 1
            server.closings shouldBe 1
        }
    }
})
