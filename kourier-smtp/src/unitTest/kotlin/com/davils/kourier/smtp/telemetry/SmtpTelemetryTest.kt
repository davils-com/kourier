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

package com.davils.kourier.smtp.telemetry

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.meterRegistry
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.smtp.SmtpEvent
import com.davils.kourier.smtp.SmtpMetricNames
import com.davils.kourier.smtp.SmtpTopics
import com.davils.kourier.smtp.builder.SmtpClientBuilder
import com.davils.kourier.smtp.fixture.ClientSetup
import com.davils.kourier.smtp.fixture.RecordingTracer
import com.davils.kourier.smtp.fixture.SERVER_TAG
import com.davils.kourier.smtp.fixture.SmtpEventLog
import com.davils.kourier.smtp.fixture.TLS
import com.davils.kourier.smtp.fixture.counted
import com.davils.kourier.smtp.fixture.find
import com.davils.kourier.smtp.fixture.gauged
import com.davils.kourier.smtp.fixture.rendered
import com.davils.kourier.smtp.fixture.smtpBus
import com.davils.kourier.smtp.fixture.stateOf
import com.davils.kourier.smtp.outcome.SmtpFailureKind
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val EMISSIONS: Int = 8
private const val ATTEMPTS: Int = 4
private const val LATER: String = "451 4.3.0 later"
private const val FIRST: String = "a@example.com"
private const val SECOND: String = "b@example.com"
private const val THIRD: String = "c@example.com"
private const val ORDERS: String = "orders"
private const val ALERTS: String = "alerts"
private val sampling: Duration = 6.seconds

class SmtpTelemetryTest : FunSpec({
    context("events").config(coroutineTestScope = true) {
        test("follow the sessions and the mails") {
            val bus = smtpBus()
            val log = SmtpEventLog(bus[SmtpTopics.EVENTS])
            val setup = ClientSetup(this) { events = bus }
            setup.server.reply("RCPT", "550 5.1.1 unknown", LATER, LATER, LATER)
            setup.server.reply("RCPT", LATER)

            val first = setup.client.send(testMail { messageId = FIRST })
            setup.client.send(testMail { messageId = SECOND })
            setup.client.send(testMail { messageId = THIRD })
            setup.client.close()

            first.shouldBeInstanceOf<SmtpSendResult.Rejected>()
            log.events() shouldContainExactly listOf(
                SmtpEvent.SessionOpened(SERVER_TAG),
                SmtpEvent.Rejected(
                    server = SERVER_TAG,
                    messageId = FIRST,
                    failure = SmtpFailureKind.RecipientsRejected,
                ),
                SmtpEvent.Failed(
                    server = SERVER_TAG,
                    messageId = SECOND,
                    failure = SmtpFailureKind.RecipientsRejected,
                    attempts = ATTEMPTS,
                ),
                SmtpEvent.Delivered(server = SERVER_TAG, messageId = THIRD, recipients = 1, attempts = 1),
                SmtpEvent.SessionClosed(SERVER_TAG),
            )
        }

        test("report sessions that failed and mails that were refused") {
            val bus = smtpBus()
            val log = SmtpEventLog(bus[SmtpTopics.EVENTS])
            val setup = ClientSetup(this) { events = bus }
            setup.server.connectFailure = IOException("refused")

            repeat(times = 3) { index -> setup.client.send(testMail { messageId = "$index@example.com" }) }

            log.events().last() shouldBe SmtpEvent.Refused(server = SERVER_TAG, messageId = "2@example.com")
            log.events().first() shouldBe SmtpEvent.SessionFailed(SERVER_TAG, SmtpFailureKind.ConnectionFailed)
        }

        test("that the topic refuses are counted") {
            val bus = smtpBus(capacity = 1)
            bus[SmtpTopics.EVENTS].consume("slow") { handle { awaitCancellation() } }
            val setup = ClientSetup(this) { events = bus }

            repeat(EMISSIONS) { setup.client.send(testMail()) }

            setup.registry.counted(SmtpMetricNames.EVENTS_REJECTED) shouldBeGreaterThan 0L
        }

        test("are not published while the topic has no consumer") {
            val setup = ClientSetup(this) { events = smtpBus() }

            setup.client.send(testMail())

            setup.registry.counted(SmtpMetricNames.EVENTS_REJECTED) shouldBe 0L
        }
    }

    context("traces").config(coroutineTestScope = true) {
        test("span every mail with the server and the message id") {
            val tracer = RecordingTracer()
            val setup = ClientSetup(this) { this.tracer = tracer }

            setup.client.send(testMail { messageId = FIRST })

            val attributes = tracer.named("smtp.send").single().attributes

            attributes["smtp.server"] shouldBe SERVER_TAG
            attributes["smtp.message_id"] shouldBe FIRST
        }
    }

    context("results").config(coroutineTestScope = true) {
        test("count a mail the closed client refused") {
            val registry = meterRegistry()
            val builder = SmtpClientBuilder()
            builder.server {
                host = "mail.example.com"
                tls = TLS
            }
            builder.meters = registry
            val configuration = builder.build()
            val telemetry = SmtpTelemetry(configuration, LogWriter())

            telemetry.sending(rendered()) { SmtpSendResult.Closed } shouldBe SmtpSendResult.Closed

            registry.counted(SmtpMetricNames.MESSAGES, "outcome" to "closed") shouldBe 1L
        }
    }

    context("health").config(coroutineTestScope = true) {
        test("is up while the client is open") {
            ClientSetup(this).client.check() shouldBe Health.Up
        }
    }

    context("meters").config(coroutineTestScope = true) {
        test("measure sizes, durations and the pool") {
            val setup = ClientSetup(this)

            setup.client.send(testMail())

            setup.registry.find(SmtpMetricNames.MESSAGE_SIZE).size shouldBe 1
            setup.registry.find(SmtpMetricNames.SEND_DURATION).size shouldBe 1
            setup.registry.find(SmtpMetricNames.SESSIONS_IDLE).size shouldBe 1
            setup.registry.find(SmtpMetricNames.SESSIONS_ACTIVE).size shouldBe 1
            setup.registry.find(SmtpMetricNames.STATE).size shouldBe 1
            setup.registry.counted(SmtpMetricNames.SESSIONS, "outcome" to "closed") shouldBe 0L
        }

        test("show the pool of every client of a registry until each of them is closed") {
            val shared = meterRegistry()
            val clients = listOf(ORDERS, ALERTS).map { label ->
                val setup = ClientSetup(this) {
                    name = label
                    meters = shared
                }
                setup.client
            }
            clients.forEach { client -> client.send(testMail()) }
            delay(sampling)

            shared.gauged(SmtpMetricNames.SESSIONS_IDLE) shouldBe mapOf(ORDERS to 1.0, ALERTS to 1.0)
            shared.gauged(SmtpMetricNames.SESSIONS_ACTIVE) shouldBe mapOf(ORDERS to 0.0, ALERTS to 0.0)
            clients.first().close()
            shared.gauged(SmtpMetricNames.SESSIONS_IDLE) shouldBe mapOf(ALERTS to 1.0)
            clients.last().close()
            shared.gauged(SmtpMetricNames.SESSIONS_ACTIVE) shouldBe emptyMap()
        }

        test("show a client as open that takes the name of a closed one") {
            val shared = meterRegistry()
            ClientSetup(this) { meters = shared }.client.close()
            val closed = shared.stateOf(SmtpMetricNames.STATE)

            ClientSetup(this) { meters = shared }

            closed shouldBe MailClientState.Closed
            shared.stateOf(SmtpMetricNames.STATE) shouldBe MailClientState.Open
        }

        test("forget the pool when the scope of the client is cancelled") {
            val shared = meterRegistry()
            ClientSetup(this) { meters = shared }
            delay(sampling)
            val seen = shared.gauged(SmtpMetricNames.SESSIONS_IDLE).size

            backgroundScope.coroutineContext.job.cancelChildren()
            testScheduler.runCurrent()

            seen shouldBe 1
            shared.gauged(SmtpMetricNames.SESSIONS_IDLE) shouldBe emptyMap()
        }
    }
})
