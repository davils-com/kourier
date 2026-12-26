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

package com.davils.kourier.imap.telemetry

import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.HealthStatus
import com.davils.kollect.core.meterRegistry
import com.davils.konfetti.core.EventBus
import com.davils.konfetti.testing.EventRecorder
import com.davils.konfetti.testing.testEventBus
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.imap.ImapEvent
import com.davils.kourier.imap.ImapMetricNames
import com.davils.kourier.imap.ImapOperation
import com.davils.kourier.imap.ImapTopics
import com.davils.kourier.imap.builder.ImapClientBuilder
import com.davils.kourier.imap.builder.ImapClientConfiguration
import com.davils.kourier.imap.fixture.ClientSetup
import com.davils.kourier.imap.fixture.RecordingLogger
import com.davils.kourier.imap.fixture.RecordingTracer
import com.davils.kourier.imap.fixture.TLS
import com.davils.kourier.imap.fixture.counted
import com.davils.kourier.imap.fixture.gauged
import com.davils.kourier.imap.fixture.rejection
import com.davils.kourier.imap.fixture.stateOf
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapFailureKind
import com.davils.kourier.imap.outcome.ImapResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.core.test.TestScope
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val SERVER: String = "imap.example.com:993"
private const val ATTEMPTS: Int = 2
private const val CAPACITY: Int = 1
private const val DEFAULT_CAPACITY: Int = 64
private const val ORDERS: String = "orders"
private const val ALERTS: String = "alerts"
private val sampling: Duration = 6.seconds

private val inbox: ImapMailboxName = ImapMailboxName.INBOX

private fun configurationOf(
    bus: EventBus? = null,
    tracer: RecordingTracer = RecordingTracer(),
    registry: MeterRegistry = meterRegistry(),
): ImapClientConfiguration {
    val builder = ImapClientBuilder()
    builder.server {
        host = "imap.example.com"
        tls = TLS
    }
    builder.events = bus
    builder.tracer = tracer
    builder.meters = registry
    return builder.build()
}

private fun TestScope.busOf(capacity: Int = DEFAULT_CAPACITY): EventBus = testEventBus(backgroundScope) {
    timeSource = testScheduler.timeSource
    topic(ImapTopics.EVENTS) { bufferCapacity = capacity }
}

class ImapTelemetryTest : FunSpec({
    context("operations").config(coroutineTestScope = true) {
        test("are counted, traced and published by their result") {
            val bus = busOf()
            val topic = bus[ImapTopics.EVENTS]
            val recorder = EventRecorder<ImapEvent>()
            topic.consume("recorder") { handle(recorder::record) }.getOrThrow()
            val tracer = RecordingTracer()
            val registry = meterRegistry()
            val telemetry = ImapTelemetry(configurationOf(bus, tracer, registry), LogWriter())

            telemetry.running(ImapOperation.Status, inbox) { ImapResult.Success(Unit, 1) }
            telemetry.running(ImapOperation.Search, null) {
                ImapResult.Rejected(ImapFailure.TlsUnavailable, 1)
            }
            telemetry.running(ImapOperation.Copy, inbox) {
                ImapResult.Failed(ImapFailure.TimedOut("slow"), ATTEMPTS)
            }
            telemetry.running(ImapOperation.Move, inbox) { ImapResult.Refused(rejection()) }
            telemetry.running(ImapOperation.Raw, inbox) { ImapResult.Closed }
            telemetry.closedOn(ImapOperation.Raw)
            telemetry.opened()
            telemetry.failed(ImapFailure.TimedOut("slow"))
            telemetry.closed()
            telemetry.started(inbox)
            telemetry.interrupted(inbox, ImapFailure.ConnectionLost("reset"))
            telemetry.stopped(inbox)
            telemetry.changed(MailClientState.Draining)

            registry.counted(ImapMetricNames.OPERATIONS, "operation" to "raw", "outcome" to "closed") shouldBe 2L
            registry.counted(ImapMetricNames.SESSIONS, "outcome" to "opened") shouldBe 1L
            val envelopes = recorder.awaitCount(topic.metrics.published.toInt())
            envelopes.map { envelope -> envelope.payload } shouldContainExactly listOf(
                ImapEvent.Rejected(SERVER, ImapOperation.Search, ImapFailureKind.TlsUnavailable),
                ImapEvent.Failed(
                    server = SERVER,
                    operation = ImapOperation.Copy,
                    failure = ImapFailureKind.TimedOut,
                    attempts = ATTEMPTS,
                ),
                ImapEvent.Refused(SERVER, ImapOperation.Move),
                ImapEvent.SessionOpened(SERVER),
                ImapEvent.SessionFailed(SERVER, ImapFailureKind.TimedOut),
                ImapEvent.SessionClosed(SERVER),
                ImapEvent.WatchStarted(SERVER, inbox),
                ImapEvent.WatchInterrupted(SERVER, inbox, ImapFailureKind.ConnectionLost),
                ImapEvent.WatchStopped(SERVER, inbox),
            )
            val operations = listOf("imap.status", "imap.search", "imap.copy", "imap.move", "imap.raw")
            operations.sumOf { name -> tracer.named(name).size } shouldBe operations.size
            tracer.named("imap.status").single().attributes["imap.mailbox"] shouldBe "INBOX"
        }

        test("count the events the bus refuses") {
            val full = busOf(CAPACITY)
            full[ImapTopics.EVENTS].consume("stuck") { handle { _ -> awaitCancellation() } }.getOrThrow()
            val registry = meterRegistry()
            val telemetry = ImapTelemetry(configurationOf(full, registry = registry), LogWriter())

            repeat(times = 4) { telemetry.opened() }

            registry.counted(ImapMetricNames.EVENTS_REJECTED) shouldBeGreaterThan 0L
        }
    }

    context("logging") {
        test("records events without a bus while the logger takes debug") {
            val logger = RecordingLogger()
            val telemetry = ImapTelemetry(configurationOf(), LogWriter(logger))

            telemetry.opened()
            ImapTelemetry(configurationOf(), LogWriter()).opened()

            logger.entries.isNotEmpty() shouldBe true
        }
    }

    context("health") {
        test("follows the state of the client") {
            val telemetry = ImapTelemetry(configurationOf(), LogWriter())

            telemetry.health(MailClientState.Open) shouldBe Health.Up
            telemetry.health(MailClientState.Draining).status shouldBe HealthStatus.Degraded
            telemetry.health(MailClientState.Closed).status shouldBe HealthStatus.Down
        }
    }

    context("meters").config(coroutineTestScope = true) {
        test("show the pool of every client of a registry until each of them is closed") {
            val shared = meterRegistry()
            val clients = listOf(ORDERS, ALERTS).map { label ->
                val setup = ClientSetup(this) {
                    name = label
                    meters = shared
                }
                setup.client
            }
            clients.forEach { client -> client.mailboxes() }
            delay(sampling)

            shared.gauged(ImapMetricNames.SESSIONS_IDLE) shouldBe mapOf(ORDERS to 1.0, ALERTS to 1.0)
            shared.gauged(ImapMetricNames.SESSIONS_ACTIVE) shouldBe mapOf(ORDERS to 0.0, ALERTS to 0.0)
            shared.gauged(ImapMetricNames.WATCHES_ACTIVE) shouldBe mapOf(ORDERS to 0.0, ALERTS to 0.0)
            clients.first().close()
            shared.gauged(ImapMetricNames.SESSIONS_IDLE) shouldBe mapOf(ALERTS to 1.0)
            clients.last().close()
            shared.gauged(ImapMetricNames.WATCHES_ACTIVE) shouldBe emptyMap()
        }

        test("show a client as open that takes the name of a closed one") {
            val shared = meterRegistry()
            ClientSetup(this) { meters = shared }.client.close()
            val closed = shared.stateOf(ImapMetricNames.STATE)

            ClientSetup(this) { meters = shared }

            closed shouldBe MailClientState.Closed
            shared.stateOf(ImapMetricNames.STATE) shouldBe MailClientState.Open
        }

        test("forget the pool when the scope of the client is cancelled") {
            val shared = meterRegistry()
            ClientSetup(this) { meters = shared }
            delay(sampling)
            val seen = shared.gauged(ImapMetricNames.SESSIONS_IDLE).size

            backgroundScope.coroutineContext.job.cancelChildren()
            testScheduler.runCurrent()

            seen shouldBe 1
            shared.gauged(ImapMetricNames.SESSIONS_IDLE) shouldBe emptyMap()
        }
    }
})
