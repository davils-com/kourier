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

package com.davils.kourier.imap.telemetry

import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.ReasonCode
import com.davils.kollect.core.meter.Counter
import com.davils.kollect.core.meter.StateSet
import com.davils.kollect.core.meter.Timer
import com.davils.kollect.core.meterRegistry
import com.davils.kollect.core.trace.SpanKind
import com.davils.kollect.core.trace.traced
import com.davils.konfetti.core.publish.Emitter
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.imap.ImapEvent
import com.davils.kourier.imap.ImapMetricNames
import com.davils.kourier.imap.ImapOperation
import com.davils.kourier.imap.ImapTopics
import com.davils.kourier.imap.builder.ImapClientConfiguration
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.pool.PoolListener
import com.davils.kourier.imap.pool.SessionPool
import com.davils.kourier.imap.watch.WatchListener
import com.davils.kourier.imap.watch.WatchRegistry

private const val CLIENT: String = "client"
private const val SERVER: String = "server"
private const val OPERATION: String = "operation"
private const val OUTCOME: String = "outcome"
private const val SUCCEEDED: String = "succeeded"
private const val REJECTED: String = "rejected"
private const val FAILED: String = "failed"
private const val REFUSED: String = "refused"
private const val CLOSED: String = "closed"
private const val OPENED: String = "opened"
private const val SPAN_PREFIX: String = "imap."
private const val SERVER_ATTRIBUTE: String = "imap.server"
private const val MAILBOX_ATTRIBUTE: String = "imap.mailbox"

@OptIn(DavilsInternal::class)
internal class ImapTelemetry(private val configuration: ImapClientConfiguration, log: LogWriter) :
    PoolListener,
    WatchListener {
    private val registry: MeterRegistry = configuration.meters ?: meterRegistry()

    private val server: String = "${configuration.server.host}:${configuration.server.port.value}"

    private val client: String = configuration.name

    private val log: ImapLog = ImapLog(log, server)

    private val emitter: Emitter<ImapEvent>? = configuration.events?.let { bus -> Emitter(bus, ImapTopics.EVENTS) }

    private val state: StateSet<MailClientState> = stateOf().with(client, server)

    private val operations: Family<Counter> = operationsOf()

    private val durations: Family<Timer> = durationsOf()

    private val sessions: Family<Counter> = sessionsOf()

    private val rejectedEvents: Counter = eventsOf().with(client, server)

    fun observe(pool: SessionPool, watches: WatchRegistry) {
        observed(name = ImapMetricNames.SESSIONS_ACTIVE, text = ACTIVE_TEXT) { pool.activeSessions }
        observed(name = ImapMetricNames.SESSIONS_IDLE, text = IDLE_TEXT) { pool.idleSessions }
        observed(name = ImapMetricNames.WATCHES_ACTIVE, text = WATCHES_TEXT) { watches.count }
    }

    fun changed(next: MailClientState) {
        state.set(next)
        log.changed(next)
    }

    suspend fun <T> running(
        operation: ImapOperation,
        mailbox: ImapMailboxName?,
        block: suspend () -> ImapResult<T>,
    ): ImapResult<T> = configuration.tracer.traced(SPAN_PREFIX + tagOf(operation), SpanKind.Client) { span ->
        span.attribute(key = SERVER_ATTRIBUTE, value = server)
        mailbox?.let { name -> span.attribute(key = MAILBOX_ATTRIBUTE, value = name.value) }
        val started = configuration.timeSource.markNow()
        val result = block()
        val timer = durations.with(client, server, tagOf(operation))
        timer.record(started.elapsedNow())
        concluded(operation, result)
        result
    }

    fun closedOn(operation: ImapOperation) {
        counted(operation, CLOSED)
    }

    override fun opened() {
        session(OPENED)
        emit { ImapEvent.SessionOpened(server) }
    }

    override fun failed(failure: ImapFailure) {
        session(FAILED)
        emit { ImapEvent.SessionFailed(server, failure.kind) }
    }

    override fun closed() {
        session(CLOSED)
        emit { ImapEvent.SessionClosed(server) }
    }

    override fun started(mailbox: ImapMailboxName) {
        emit { ImapEvent.WatchStarted(server, mailbox) }
    }

    override fun interrupted(mailbox: ImapMailboxName, failure: ImapFailure) {
        emit { ImapEvent.WatchInterrupted(server, mailbox, failure.kind) }
    }

    override fun stopped(mailbox: ImapMailboxName) {
        emit { ImapEvent.WatchStopped(server, mailbox) }
    }

    fun health(current: MailClientState): Health = when (current) {
        MailClientState.Open -> Health.Up
        MailClientState.Draining -> Health.degraded(ReasonCode.StateMatched)
        MailClientState.Closed -> Health.down(ReasonCode.StateMatched)
    }

    private fun concluded(operation: ImapOperation, result: ImapResult<*>) {
        when (result) {
            is ImapResult.Success -> {
                counted(operation, SUCCEEDED)
            }

            is ImapResult.Rejected -> {
                concluded(operation, REJECTED) {
                    ImapEvent.Rejected(server, operation, result.failure.kind)
                }
            }

            is ImapResult.Failed -> {
                concluded(operation, FAILED) {
                    ImapEvent.Failed(
                        server = server,
                        operation = operation,
                        failure = result.failure.kind,
                        attempts = result.attempts,
                    )
                }
            }

            is ImapResult.Refused -> {
                concluded(operation, REFUSED) { ImapEvent.Refused(server, operation) }
            }

            is ImapResult.Closed -> {
                closedOn(operation)
            }
        }
    }

    private inline fun concluded(operation: ImapOperation, outcome: String, event: () -> ImapEvent) {
        counted(operation, outcome)
        emit(event)
    }

    private fun counted(operation: ImapOperation, outcome: String) {
        val counter = operations.with(client, server, tagOf(operation), outcome)
        counter.increment()
    }

    private fun session(outcome: String) {
        val counter = sessions.with(client, server, outcome)
        counter.increment()
    }

    private inline fun emit(event: () -> ImapEvent) {
        val isPublished = emitter?.hasConsumers == true
        if (!isPublished && !log.isLogging) return
        announce(event(), isPublished)
    }

    private fun announce(event: ImapEvent, isPublished: Boolean) {
        log.record(event)
        if (!isPublished) return
        val isSent = emitter?.send(event) ?: return
        if (!isSent) rejectedEvents.increment()
    }

    private fun tagOf(operation: ImapOperation): String = operation.name.lowercase()

    private fun stateOf(): Family<StateSet<MailClientState>> {
        val registration = registry.stateSet(name = ImapMetricNames.STATE, initial = MailClientState.Open) {
            description = STATE_TEXT
            labelKeys(CLIENT, SERVER)
        }
        return registration.family
    }

    private fun operationsOf(): Family<Counter> {
        val registration = registry.counter(ImapMetricNames.OPERATIONS) {
            description = OPERATIONS_TEXT
            labelKeys(CLIENT, SERVER, OPERATION, OUTCOME)
        }
        return registration.family
    }

    private fun durationsOf(): Family<Timer> {
        val registration = registry.timer(ImapMetricNames.OPERATION_DURATION) {
            description = DURATION_TEXT
            labelKeys(CLIENT, SERVER, OPERATION)
        }
        return registration.family
    }

    private fun sessionsOf(): Family<Counter> {
        val registration = registry.counter(ImapMetricNames.SESSIONS) {
            description = SESSIONS_TEXT
            labelKeys(CLIENT, SERVER, OUTCOME)
        }
        return registration.family
    }

    private fun eventsOf(): Family<Counter> {
        val registration = registry.counter(ImapMetricNames.EVENTS_REJECTED) {
            description = EVENTS_TEXT
            labelKeys(CLIENT, SERVER)
        }
        return registration.family
    }

    private fun observed(name: String, text: String, value: () -> Int) {
        registry.observedGauge(
            name = name,
            configure = {
                description = text
                labelKeys(CLIENT, SERVER)
            },
        ) { observe(value().toDouble(), client, server) }
    }

    private companion object {
        const val STATE_TEXT: String = "Whether the IMAP client is open, draining or closed."
        const val OPERATIONS_TEXT: String = "The operations the IMAP client ran, by their result."
        const val DURATION_TEXT: String = "How long an operation of the IMAP client took, retries included."
        const val SESSIONS_TEXT: String = "The sessions with the IMAP server, by what happened to them."
        const val EVENTS_TEXT: String = "The events of the IMAP client that the event bus did not take."
        const val ACTIVE_TEXT: String = "The IMAP sessions that run an operation."
        const val IDLE_TEXT: String = "The IMAP sessions that wait in the pool."
        const val WATCHES_TEXT: String = "The mailboxes the IMAP client watches."
    }
}
