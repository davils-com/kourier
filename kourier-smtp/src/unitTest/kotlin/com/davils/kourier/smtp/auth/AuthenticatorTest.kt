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

package com.davils.kourier.smtp.auth

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.smtp.fixture.FakeSmtpServer
import com.davils.kourier.smtp.fixture.sourceOf
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.protocol.Capabilities
import com.davils.kourier.smtp.protocol.SmtpConversation
import com.davils.kourier.smtp.protocol.SmtpReply
import com.davils.krypt.core.SecretText
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.io.encoding.Base64
import kotlin.time.Duration.Companion.seconds

private const val USER: String = "kourier"
private const val OK: Int = 250
private const val PASSWORD: String = "s3cret"
private const val PLAIN: String = "PLAIN"
private const val LOGIN: String = "LOGIN"
private const val XOAUTH2: String = "XOAUTH2"
private val password = MailCredentials.Password(USER, SecretText.of(PASSWORD))
private val oauth = MailCredentials.OAuth2(USER) { SecretText.of("token") }

private fun offering(vararg mechanisms: String): Capabilities =
    Capabilities.of(SmtpReply(OK, listOf("fake.example", "AUTH " + mechanisms.joinToString(" "))))

private suspend fun secured(server: FakeSmtpServer): SmtpConversation {
    server.isSecureFromStart = true
    val conversation = SmtpConversation(server.connect(), commandTimeout = 1.seconds)
    conversation.reply()
    return conversation
}

private fun authenticatorOf(credentials: MailCredentials): Authenticator =
    Authenticator(sourceOf(CredentialsProvider.of(credentials)))

private suspend fun authenticated(
    credentials: MailCredentials,
    server: FakeSmtpServer,
    vararg mechanisms: String,
): AuthOutcome = authenticatorOf(credentials).authenticate(secured(server), offering(*mechanisms))

private fun failureOf(outcome: AuthOutcome): SmtpFailure = outcome.shouldBeInstanceOf<AuthOutcome.Failed>().failure

private fun decoded(command: String): String = Base64.decode(command.substringAfterLast(' ')).decodeToString()

class AuthenticatorTest : FunSpec({
    context("plain") {
        test("sends the user and the password in one step") {
            val server = FakeSmtpServer()

            authenticated(password, server, PLAIN, LOGIN) shouldBe AuthOutcome.Authenticated
            decoded(server.commands.single()) shouldBe "\u0000kourier\u0000$PASSWORD"
        }
    }

    context("login") {
        test("answers both challenges") {
            val server = FakeSmtpServer()

            authenticated(password, server, LOGIN) shouldBe AuthOutcome.Authenticated
            server.commands.first() shouldBe "AUTH LOGIN"
            decoded(server.commands[1]) shouldBe USER
            decoded(server.commands[2]) shouldBe PASSWORD
        }

        test("stops when the server does not challenge") {
            val server = FakeSmtpServer()
            server.reply(LOGIN, "504 5.5.4 not now")

            failureOf(authenticated(password, server, LOGIN)).shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>()
            server.commands shouldBe listOf("AUTH LOGIN")
        }

        test("reports a refused password") {
            val server = FakeSmtpServer()
            server.reply("PASSWORD", "535 5.7.8 bad credentials")

            val failure = failureOf(authenticated(password, server, LOGIN))

            failure.shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>().isTransient shouldBe false
        }
    }

    context("xoauth2") {
        test("sends the bearer token") {
            val server = FakeSmtpServer()

            authenticated(oauth, server, XOAUTH2) shouldBe AuthOutcome.Authenticated
            decoded(server.commands.single()) shouldBe "user=kourier\u0001auth=Bearer token\u0001\u0001"
        }

        test("acknowledges the error challenge before failing") {
            val server = FakeSmtpServer()
            server.reply("AUTH", "334 eyJzdGF0dXMiOiI0MDEifQ==")

            authenticated(oauth, server, XOAUTH2).shouldBeInstanceOf<AuthOutcome.Failed>()
            server.commands.last() shouldBe ""
        }

        test("needs the server to offer it") {
            val outcome = authenticated(oauth, FakeSmtpServer(), PLAIN)

            failureOf(outcome).shouldBeInstanceOf<SmtpFailure.AuthenticationUnavailable>()
        }
    }

    context("refusals") {
        test("never sends credentials without tls") {
            val server = FakeSmtpServer()
            val conversation = SmtpConversation(server.connect(), commandTimeout = 1.seconds)

            val outcome = authenticatorOf(password).authenticate(conversation, offering(PLAIN))

            failureOf(outcome) shouldBe SmtpFailure.AuthenticationUnavailable("credentials are only sent over TLS")
            server.commands.shouldBeEmpty()
        }

        test("needs a mechanism the server offers") {
            val outcome = authenticated(password, FakeSmtpServer(), "CRAM-MD5")

            failureOf(outcome).shouldBeInstanceOf<SmtpFailure.AuthenticationUnavailable>()
        }
    }

    context("a provider that fails") {
        test("sends nothing and is reported as transient without quoting it") {
            val server = FakeSmtpServer()
            val source = sourceOf { error("vault said $PASSWORD") }

            val outcome = Authenticator(source).authenticate(secured(server), offering(PLAIN))

            failureOf(outcome) shouldBe
                SmtpFailure.AuthenticationUnavailable("the credentials could not be fetched", isTransient = true)
            server.commands.shouldBeEmpty()
        }

        test("is not asked without tls") {
            val conversation = SmtpConversation(FakeSmtpServer().connect(), commandTimeout = 1.seconds)
            val source = sourceOf { error("asked") }

            failureOf(Authenticator(source).authenticate(conversation, offering(PLAIN))) shouldBe
                SmtpFailure.AuthenticationUnavailable("credentials are only sent over TLS")
        }
    }

    context("credentials") {
        test("never render the secret") {
            password.toString() shouldNotContain PASSWORD
            oauth.toString() shouldBe "OAuth2(username=kourier, token=****)"
        }
    }
})
