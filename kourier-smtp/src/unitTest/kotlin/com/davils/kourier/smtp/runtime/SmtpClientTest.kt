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
import com.davils.kollect.core.health.HealthStatus
import com.davils.kontinuity.circuitbreaker.CallNotPermittedException
import com.davils.kontinuity.policy.resilience
import com.davils.kontinuity.timelimiter.timeLimiter
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.smtp.SmtpMetricNames
import com.davils.kourier.smtp.fixture.ClientSetup
import com.davils.kourier.smtp.fixture.SERVER_TAG
import com.davils.kourier.smtp.fixture.counted
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val ATTEMPTS: Int = 4
private const val TWO: Int = 2
private const val OUTCOME: String = "outcome"
private const val REFUSED: String = "refused"

class SmtpClientTest : FunSpec({
    context("sending").config(coroutineTestScope = true) {
        test("delivers a mail in one attempt") {
            val setup = ClientSetup(this)

            val result = setup.client.send(testMail())

            val delivered = result.shouldBeInstanceOf<SmtpSendResult.Delivered>()
            delivered.attempts shouldBe 1
            delivered.messageId shouldMatch Regex("[0-9a-f]{32}@example.com")
            setup.server.messages.size shouldBe 1
            setup.registry.counted(
                SmtpMetricNames.MESSAGES,
                OUTCOME to "delivered",
                "server" to SERVER_TAG,
            ) shouldBe 1L
            setup.registry.counted(SmtpMetricNames.RECIPIENTS, OUTCOME to "accepted") shouldBe 1L
            setup.registry.counted(SmtpMetricNames.SESSIONS, OUTCOME to "opened") shouldBe 1L
        }

        test("retries a transient failure") {
            val setup = ClientSetup(this)
            setup.server.reply("RCPT", "451 4.3.0 try again")

            val result = setup.client.send(testMail())

            result.shouldBeInstanceOf<SmtpSendResult.Delivered>().attempts shouldBe TWO
        }

        test("gives up when every attempt fails") {
            val setup = ClientSetup(this)
            setup.server.connectFailure = IOException(REFUSED)

            setup.client.send(testMail()) shouldBe
                SmtpSendResult.Failed(SmtpFailure.ConnectionFailed(REFUSED), ATTEMPTS)
            setup.registry.counted(SmtpMetricNames.MESSAGES, OUTCOME to "failed") shouldBe 1L
            setup.registry.counted(SmtpMetricNames.SESSIONS, OUTCOME to "failed") shouldBe ATTEMPTS.toLong()
        }

        test("never repeats a permanent failure") {
            val setup = ClientSetup(this)
            setup.server.reply("RCPT", "550 5.1.1 unknown user")

            val result = setup.client.send(testMail())

            result.shouldBeInstanceOf<SmtpSendResult.Rejected>().attempts shouldBe 1
            result.failure.shouldBeInstanceOf<SmtpFailure.RecipientsRejected>()
            setup.registry.counted(SmtpMetricNames.MESSAGES, OUTCOME to "rejected") shouldBe 1L
        }

        test("is refused once the circuit breaker opened") {
            val setup = ClientSetup(this)
            setup.server.connectFailure = IOException(REFUSED)

            setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Failed>()
            setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Failed>()
            val refused = setup.client.send(testMail())

            refused
                .shouldBeInstanceOf<SmtpSendResult.Refused>()
                .rejection
                .shouldBeInstanceOf<CallNotPermittedException>()
            setup.registry.counted(SmtpMetricNames.MESSAGES, OUTCOME to "refused") shouldBe 1L
        }

        test("reports an attempt that took too long") {
            val setup = ClientSetup(this, opening = { open ->
                delay(1.minutes)
                open()
            }) {
                resilience = resilience("limited") { timeLimiter(timeLimiter("limited") { timeout = 10.milliseconds }) }
            }

            val result = setup.client.send(testMail())

            result
                .shouldBeInstanceOf<SmtpSendResult.Failed>()
                .failure
                .shouldBeInstanceOf<SmtpFailure.TimedOut>()
        }

        test("lets a programming error through") {
            val setup = ClientSetup(this, opening = { error("bug") })

            shouldThrow<IllegalStateException> { setup.client.send(testMail()) }
        }
    }

    context("lifecycle").config(coroutineTestScope = true) {
        test("refuses mails after it was closed and quits its sessions") {
            val setup = ClientSetup(this)
            setup.client.send(testMail())

            setup.client.close()
            setup.client.close()

            setup.client.state.value shouldBe MailClientState.Closed
            setup.client.send(testMail()) shouldBe SmtpSendResult.Closed
            setup.client.check().status shouldBe HealthStatus.Down
            setup.quits() shouldBe 1
            setup.registry.counted(SmtpMetricNames.MESSAGES, OUTCOME to "closed") shouldBe 1L
        }

        test("drains by waiting for the mails in flight") {
            val setup = ClientSetup(this, opening = { open ->
                delay(1.minutes)
                open()
            })
            val sending = backgroundScope.async { setup.client.send(testMail()) }
            testScheduler.runCurrent()

            setup.client.drain(1.seconds) shouldBe false
            setup.client.state.value shouldBe MailClientState.Draining
            setup.client.check().status shouldBe HealthStatus.Degraded
            setup.client.send(testMail()) shouldBe SmtpSendResult.Closed
            setup.client.drain(2.minutes) shouldBe true
            sending.await().shouldBeInstanceOf<SmtpSendResult.Delivered>()
        }

        test("evicts sessions that waited too long") {
            val setup = ClientSetup(this) { pool { idleTimeout = 10.seconds } }
            setup.client.send(testMail())

            delay(20.seconds)

            setup.quits() shouldBe 1
        }

        test("is healthy while it is open and renders its state") {
            val setup = ClientSetup(this)

            setup.client.check() shouldBe Health.Up
            setup.client.toString() shouldStartWith "SmtpClient(smtp, SmtpServer(mail.example.com:587"
        }
    }
})
