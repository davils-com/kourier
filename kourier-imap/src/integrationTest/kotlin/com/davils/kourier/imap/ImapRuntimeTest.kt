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

package com.davils.kourier.imap

import com.davils.knot.shutdown.shutdown
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.HealthStatus
import com.davils.kollect.core.meterRegistry
import com.davils.konfetti.testing.EventRecorder
import com.davils.konfetti.testing.testEventBus
import com.davils.kontinuity.circuitbreaker.CallNotPermittedException
import com.davils.kore.core.size.kibibytes
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.imap.fixture.ImapTarget
import com.davils.kourier.imap.fixture.Messages
import com.davils.kourier.imap.fixture.counted
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.freshMailbox
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.inspectors.forAll
import io.kotest.matchers.longs.shouldBeGreaterThanOrEqual
import io.kotest.matchers.longs.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.net.ServerSocket
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val OPERATIONS: Int = 12
private const val SESSIONS: Int = 2
private const val OUTAGE_CALLS: Int = 3

private fun closedPort(): Int = ServerSocket(0).use { socket -> socket.localPort }

private fun counted(registry: MeterRegistry, outcome: String): Long =
    registry.counted(ImapMetricNames.SESSIONS, "outcome" to outcome)

class ImapRuntimeTest : FunSpec({
    val dovecot = dovecot()

    context("the pool").config(enabledIf = { isDockerAvailable }) {
        test("shares a few sessions between many operations") {
            val registry = meterRegistry()

            val results = imap(dovecot.implicit(), configure = {
                pool { maxSessions = SESSIONS }
                meters = registry
            }) { client ->
                coroutineScope { List(OPERATIONS) { async { client.mailboxes() } }.awaitAll() }
            }

            results.forAll { result -> result.shouldBeInstanceOf<ImapResult.Success<*>>() }
            counted(registry, "opened") shouldBeLessThanOrEqual SESSIONS.toLong()
        }

        test("closes sessions that stayed idle too long") {
            val registry = meterRegistry()

            imap(dovecot.implicit(), configure = {
                pool { idleTimeout = 200.milliseconds }
                meters = registry
            }) { client ->
                client.mailboxes()
                delay(1.seconds)
            }

            counted(registry, "closed") shouldBeGreaterThanOrEqual 1L
        }
    }

    context("the limits").config(enabledIf = { isDockerAvailable }) {
        test("refuse a message larger than allowed") {
            val result = imap(dovecot.implicit(), configure = { limits { maxMessageSize = 1.kibibytes } }) { client ->
                val mailbox = client.freshMailbox()
                val ref = checkNotNull(checkNotNull(mailbox.append(Messages.of("incident.eml")).valueOrNull).ref)
                mailbox.raw(ref)
            }

            result
                .shouldBeInstanceOf<ImapResult.Rejected>()
                .failure
                .shouldBeInstanceOf<ImapFailure.MessageTooLarge>()
        }

        test("refuse a message with more parts than allowed") {
            val result = imap(dovecot.implicit(), configure = { limits { maxParts = 2 } }) { client ->
                val mailbox = client.freshMailbox()
                val ref = checkNotNull(checkNotNull(mailbox.append(Messages.of("incident.eml")).valueOrNull).ref)
                mailbox.message(ref)
            }

            result
                .shouldBeInstanceOf<ImapResult.Rejected>()
                .failure
                .shouldBeInstanceOf<ImapFailure.ProtocolViolation>()
        }
    }

    context("a server that cannot be reached") {
        test("is retried and then cut off by the circuit breaker") {
            val target = ImapTarget(closedPort(), MailSecurity.Implicit)

            val results = imap(target) { client -> List(OUTAGE_CALLS) { client.mailboxes() } }

            val failed = results.first().shouldBeInstanceOf<ImapResult.Failed>()
            failed.failure.shouldBeInstanceOf<ImapFailure.ConnectionFailed>()
            val refused = results.last().shouldBeInstanceOf<ImapResult.Refused>()
            refused.rejection.shouldBeInstanceOf<CallNotPermittedException>()
        }
    }

    context("a client in a coordinated shutdown") {
        test("leaves the shutdown when it is closed first") {
            val report = coroutineScope {
                val coordinated = shutdown(this)
                val target = ImapTarget(closedPort(), MailSecurity.Implicit)
                imap(target, configure = { shutdown = coordinated }) { client -> client.close() }
                coordinated.initiate()
            }

            report.tasks shouldBe emptyList()
        }

        test("closes by hand when the shutdown has already run") {
            val client = coroutineScope {
                val coordinated = shutdown(this)
                coordinated.initiate()
                val target = ImapTarget(closedPort(), MailSecurity.Implicit)
                imap(target, configure = { shutdown = coordinated }) { client -> client }
            }

            client.state.value shouldBe MailClientState.Closed
        }
    }

    context("the lifetime").config(enabledIf = { isDockerAvailable }) {
        test("refuses operations once the client drains and reports its health") {
            imap(dovecot.implicit()) { client ->
                client.check() shouldBe Health.Up
                client.drain(1.seconds) shouldBe true
                client.state.value shouldBe MailClientState.Draining
                client.mailboxes() shouldBe ImapResult.Closed
                client.close()
                client.state.value shouldBe MailClientState.Closed
                client.check().status shouldBe HealthStatus.Down
                client.toString() shouldBe client.toString()
            }
        }

        test("publishes what happened to its sessions and operations") {
            val scope = CoroutineScope(SupervisorJob())
            val bus = testEventBus(scope) { topic(ImapTopics.EVENTS) }
            val topic = bus[ImapTopics.EVENTS]
            val recorder = EventRecorder<ImapEvent>()
            topic.consume("recorder") { handle(recorder::record) }.getOrThrow()

            imap(dovecot.implicit(), configure = { events = bus }) { client ->
                client.mailboxes()
                client.delete(ImapMailboxName("missing-mailbox"))
                val mailbox = client.freshMailbox()
                coroutineScope {
                    val watched = async { mailbox.watch().collect { } }
                    delay(1.seconds)
                    watched.cancel()
                }
            }

            val events = recorder.awaitCount(topic.metrics.published.toInt()).map { envelope -> envelope.payload }
            scope.cancel()
            events.any { event -> event is ImapEvent.SessionOpened } shouldBe true
            events.any { event -> event is ImapEvent.Rejected } shouldBe true
            events.any { event -> event is ImapEvent.WatchStarted } shouldBe true
            events.any { event -> event is ImapEvent.SessionClosed } shouldBe true
        }
    }
})
