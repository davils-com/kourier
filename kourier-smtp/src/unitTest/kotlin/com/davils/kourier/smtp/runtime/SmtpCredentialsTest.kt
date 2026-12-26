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

package com.davils.kourier.smtp.runtime

import com.davils.kollect.core.health.Health
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.smtp.SmtpEvent
import com.davils.kourier.smtp.SmtpTopics
import com.davils.kourier.smtp.fixture.ClientSetup
import com.davils.kourier.smtp.fixture.RecordingLogger
import com.davils.kourier.smtp.fixture.SERVER_TAG
import com.davils.kourier.smtp.fixture.SmtpEventLog
import com.davils.kourier.smtp.fixture.smtpBus
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpFailureKind
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import com.davils.krypt.core.SecretText
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.awaitCancellation
import kotlin.io.encoding.Base64

private const val USER: String = "kourier"
private const val OLD: String = "0ld-s3cret"
private const val NEW: String = "n3w-s3cret"
private const val ATTEMPTS: Int = 4
private const val SENDS: Int = 5
private const val REFUSAL: String = "535 5.7.8 bad credentials"

private fun passwordOf(text: String): MailCredentials = MailCredentials.Password(USER, SecretText.of(text))

private fun rotating(vararg secrets: String): CredentialsProvider {
    val pending = ArrayDeque(secrets.toList())
    return CredentialsProvider { passwordOf(pending.removeFirst()) }
}

private fun ClientSetup.logins(): List<String> {
    val commands = server.commands.filter { command -> command.startsWith("AUTH PLAIN ") }
    val responses = commands.map { command -> Base64.decode(command.substringAfterLast(' ')).decodeToString() }
    return responses.map { response -> response.substringAfterLast('\u0000') }
}

class SmtpCredentialsTest : FunSpec({
    context("a provider of the credentials").config(coroutineTestScope = true) {
        test("is asked by every new session, so a rotated password needs no new client") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = rotating(OLD, NEW)
                pool { maxMessagesPerSession = 1 }
            }

            repeat(times = 2) { setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Delivered>() }

            setup.logins() shouldContainExactly listOf(OLD, NEW)
        }

        test("is not asked while a session is reused") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = rotating(OLD)
            }

            repeat(times = 2) { setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Delivered>() }

            setup.logins() shouldContainExactly listOf(OLD)
        }

        test("is asked again after the server refused what it handed out") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = rotating(OLD, NEW)
            }
            setup.server.reply("AUTH", REFUSAL)

            val refused = setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Rejected>()
            val delivered = setup.client.send(testMail())

            refused.failure.shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>()
            delivered.shouldBeInstanceOf<SmtpSendResult.Delivered>()
            setup.logins() shouldContainExactly listOf(OLD, NEW)
        }
    }

    context("credentials that cannot be fetched").config(coroutineTestScope = true) {
        test("fail the delivery with a result and never with an exception") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { error("vault said $OLD") }
            }

            setup.client.send(testMail()) shouldBe SmtpSendResult.Failed(
                failure = SmtpFailure.AuthenticationUnavailable(
                    reason = "the credentials could not be fetched",
                    isTransient = true,
                ),
                attempts = ATTEMPTS,
            )
            setup.server.closings shouldBe ATTEMPTS
        }

        test("are retried until the provider recovers") {
            val answers = ArrayDeque(listOf<() -> MailCredentials>({ error("sealed") }, { passwordOf(NEW) }))
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { answers.removeFirst()() }
            }

            val delivered = setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Delivered>()

            delivered.attempts shouldBe 2
        }

        test("contain a token of oauth that fails or never comes") {
            val failing = ClientSetup(this) { credentials = MailCredentials.OAuth2(USER) { error("no token") } }
            val stuck = ClientSetup(this) { credentials = MailCredentials.OAuth2(USER) { awaitCancellation() } }

            val results = listOf(failing, stuck).map { setup -> setup.client.send(testMail()) }

            val reasons = results.map { result ->
                val failed = result.shouldBeInstanceOf<SmtpSendResult.Failed>()
                failed.failure.shouldBeInstanceOf<SmtpFailure.AuthenticationUnavailable>().reason
            }
            reasons shouldContainExactly
                listOf("the credentials could not be fetched", "the credentials were not fetched in time")
        }

        test("say nothing about the server, so the circuit breaker stays closed") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { error("sealed") }
            }

            repeat(SENDS) { setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Failed>() }

            setup.client.check() shouldBe Health.Up
        }

        test("never show the secret in an event, a record or a text") {
            val bus = smtpBus()
            val log = SmtpEventLog(bus[SmtpTopics.EVENTS])
            val records = RecordingLogger()
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { error("vault said $OLD") }
                events = bus
                logger = records
            }

            val result = setup.client.send(testMail())

            val events = log.events()
            events shouldContain SmtpEvent.SessionFailed(SERVER_TAG, SmtpFailureKind.AuthenticationUnavailable)
            val texts = events.map(SmtpEvent::toString) + "$result" + "${setup.client}" + "${setup.configuration}"
            val written = records.entries.map { entry ->
                val event = entry.event
                listOf(event.message, event.fields, event.cause).toString()
            }
            (texts + written).forEach { text -> text shouldNotContain OLD }
        }
    }
})
