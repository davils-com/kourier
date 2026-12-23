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

package com.davils.kourier.smtp.telemetry

import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.ReasonCode
import com.davils.kollect.core.meter.Counter
import com.davils.kollect.core.meter.Histogram
import com.davils.kollect.core.meter.MeasureUnit
import com.davils.kollect.core.meter.StateSet
import com.davils.kollect.core.meter.Timer
import com.davils.kollect.core.meterRegistry
import com.davils.kollect.core.trace.SpanKind
import com.davils.kollect.core.trace.traced
import com.davils.konfetti.core.publish.Emitter
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.smtp.SmtpEvent
import com.davils.kourier.smtp.SmtpMetricNames
import com.davils.kourier.smtp.SmtpTopics
import com.davils.kourier.smtp.builder.SmtpClientConfiguration
import com.davils.kourier.smtp.mime.RenderedMail
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.smtp.pool.PoolListener
import com.davils.kourier.smtp.pool.SessionPool

private const val CLIENT: String = "client"
private const val SERVER: String = "server"
private const val OUTCOME: String = "outcome"
private const val DELIVERED: String = "delivered"
private const val REJECTED: String = "rejected"
private const val FAILED: String = "failed"
private const val REFUSED: String = "refused"
private const val CLOSED: String = "closed"
private const val ACCEPTED: String = "accepted"
private const val OPENED: String = "opened"
private const val SEND_OPERATION: String = "smtp.send"
private const val SERVER_ATTRIBUTE: String = "smtp.server"
private const val MESSAGE_ATTRIBUTE: String = "smtp.message_id"

@OptIn(DavilsInternal::class)
internal class SmtpTelemetry(private val configuration: SmtpClientConfiguration, log: LogWriter) : PoolListener {
    private val registry: MeterRegistry = configuration.meters ?: meterRegistry()

    private val server: String = "${configuration.server.host}:${configuration.server.port.value}"

    private val client: String = configuration.name

    private val log: SmtpLog = SmtpLog(log, server)

    private val emitter: Emitter<SmtpEvent>? = configuration.events?.let { bus -> Emitter(bus, SmtpTopics.EVENTS) }

    private val state: StateSet<MailClientState> = stateOf().with(client, server)

    private val messages: Family<Counter> = counterOf(name = SmtpMetricNames.MESSAGES, text = MESSAGES_TEXT)

    private val recipients: Family<Counter> = counterOf(name = SmtpMetricNames.RECIPIENTS, text = RECIPIENTS_TEXT)

    private val sessions: Family<Counter> = counterOf(name = SmtpMetricNames.SESSIONS, text = SESSIONS_TEXT)

    private val duration: Timer = durationOf().with(client, server)

    private val sizes: Histogram = sizeOf().with(client, server)

    private val rejectedEvents: Counter = eventsOf().with(client, server)

    fun observe(pool: SessionPool) {
        observed(name = SmtpMetricNames.SESSIONS_ACTIVE, text = ACTIVE_TEXT) { pool.activeSessions }
        observed(name = SmtpMetricNames.SESSIONS_IDLE, text = IDLE_TEXT) { pool.idleSessions }
    }

    fun changed(next: MailClientState) {
        state.set(next)
        log.changed(next)
    }

    suspend fun sending(mail: RenderedMail, block: suspend () -> SmtpSendResult): SmtpSendResult =
        configuration.tracer.traced(SEND_OPERATION, SpanKind.Client) { traced ->
            traced.attribute(key = SERVER_ATTRIBUTE, value = server)
            traced.attribute(key = MESSAGE_ATTRIBUTE, value = mail.messageId)
            val started = configuration.timeSource.markNow()
            val result = block()
            duration.record(started.elapsedNow())
            sent(mail, result)
            result
        }

    fun closedOnSend() {
        counted(messages, CLOSED)
    }

    override fun opened() {
        counted(sessions, OPENED)
        emit { SmtpEvent.SessionOpened(server) }
    }

    override fun failed(failure: SmtpFailure) {
        counted(sessions, FAILED)
        emit { SmtpEvent.SessionFailed(server, failure.kind) }
    }

    override fun closed() {
        counted(sessions, CLOSED)
        emit { SmtpEvent.SessionClosed(server) }
    }

    fun health(current: MailClientState): Health = when (current) {
        MailClientState.Open -> Health.Up
        MailClientState.Draining -> Health.degraded(ReasonCode.StateMatched)
        MailClientState.Closed -> Health.down(ReasonCode.StateMatched)
    }

    private fun sent(mail: RenderedMail, result: SmtpSendResult) {
        sizes.record(mail.size.toDouble())
        when (result) {
            is SmtpSendResult.Delivered -> {
                delivered(mail, result)
            }

            is SmtpSendResult.Rejected -> {
                concluded(REJECTED) {
                    SmtpEvent.Rejected(server, mail.messageId, result.failure.kind)
                }
            }

            is SmtpSendResult.Failed -> {
                concluded(FAILED) {
                    SmtpEvent.Failed(
                        server = server,
                        messageId = mail.messageId,
                        failure = result.failure.kind,
                        attempts = result.attempts,
                    )
                }
            }

            is SmtpSendResult.Refused -> {
                concluded(REFUSED) { SmtpEvent.Refused(server, mail.messageId) }
            }

            is SmtpSendResult.Closed -> {
                counted(messages, CLOSED)
            }
        }
    }

    private fun delivered(mail: RenderedMail, result: SmtpSendResult.Delivered) {
        val accepted = recipients.with(client, server, ACCEPTED)
        accepted.add(result.accepted.size.toLong())
        val refused = recipients.with(client, server, REJECTED)
        refused.add(result.rejected.size.toLong())
        concluded(DELIVERED) {
            SmtpEvent.Delivered(
                server = server,
                messageId = mail.messageId,
                recipients = result.accepted.size,
                attempts = result.attempts,
            )
        }
    }

    private inline fun concluded(outcome: String, event: () -> SmtpEvent) {
        counted(messages, outcome)
        emit(event)
    }

    private fun counted(family: Family<Counter>, outcome: String) {
        val counter = family.with(client, server, outcome)
        counter.increment()
    }

    private inline fun emit(event: () -> SmtpEvent) {
        val isPublished = emitter?.hasConsumers == true
        if (!isPublished && !log.isLogging) return
        announce(event(), isPublished)
    }

    private fun announce(event: SmtpEvent, isPublished: Boolean) {
        log.record(event)
        if (!isPublished) return
        val isSent = emitter?.send(event) ?: return
        if (!isSent) rejectedEvents.increment()
    }

    private fun stateOf(): Family<StateSet<MailClientState>> {
        val registration = registry.stateSet(name = SmtpMetricNames.STATE, initial = MailClientState.Open) {
            description = STATE_TEXT
            labelKeys(CLIENT, SERVER)
        }
        return registration.family
    }

    private fun counterOf(name: String, text: String): Family<Counter> {
        val registration = registry.counter(name) {
            description = text
            labelKeys(CLIENT, SERVER, OUTCOME)
        }
        return registration.family
    }

    private fun durationOf(): Family<Timer> {
        val registration = registry.timer(SmtpMetricNames.SEND_DURATION) {
            description = DURATION_TEXT
            labelKeys(CLIENT, SERVER)
        }
        return registration.family
    }

    private fun sizeOf(): Family<Histogram> {
        val registration = registry.histogram(SmtpMetricNames.MESSAGE_SIZE) {
            description = SIZE_TEXT
            unit = MeasureUnit.BYTES
            labelKeys(CLIENT, SERVER)
        }
        return registration.family
    }

    private fun eventsOf(): Family<Counter> {
        val registration = registry.counter(SmtpMetricNames.EVENTS_REJECTED) {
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
        const val STATE_TEXT: String = "Whether the SMTP client is open, draining or closed."
        const val MESSAGES_TEXT: String = "The mails the SMTP client sent, by their result."
        const val RECIPIENTS_TEXT: String = "The recipients of delivered mails, by whether the server accepted them."
        const val SESSIONS_TEXT: String = "The sessions with the SMTP server, by what happened to them."
        const val DURATION_TEXT: String = "How long sending a mail took, retries included."
        const val SIZE_TEXT: String = "The size of the mails the SMTP client sent."
        const val EVENTS_TEXT: String = "The events of the SMTP client that the event bus did not take."
        const val ACTIVE_TEXT: String = "The SMTP sessions that are delivering a mail."
        const val IDLE_TEXT: String = "The SMTP sessions that wait in the pool."
    }
}
