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

import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.HealthStatus
import com.davils.kontinuity.circuitbreaker.CircuitBreaker
import com.davils.kontinuity.circuitbreaker.healthIndicator
import com.davils.kontinuity.core.CallFailure
import com.davils.kontinuity.core.CallTimeoutException
import com.davils.kontinuity.core.attempt
import com.davils.kontinuity.policy.Policy
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.failure.FailureReporter
import com.davils.kourier.core.lifecycle.Admission
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.core.shutdown.adopt
import com.davils.kourier.smtp.SmtpClient
import com.davils.kourier.smtp.builder.SmtpClientConfiguration
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.mime.MailRenderer
import com.davils.kourier.smtp.mime.RenderedMail
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.smtp.pool.SessionPool
import com.davils.kourier.smtp.resilience.SmtpDeliveryException
import com.davils.kourier.smtp.session.DeliveryOutcome
import com.davils.kourier.smtp.session.SessionOpening
import com.davils.kourier.smtp.telemetry.SmtpTelemetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@OptIn(DavilsInternal::class)
internal class PooledSmtpClient(
    private val configuration: SmtpClientConfiguration,
    private val resilience: Policy,
    scope: CoroutineScope,
    opener: suspend () -> SessionOpening,
) : SmtpClient {
    private val log: LogWriter = LogWriter(configuration.logger).child(configuration.name)

    private val reporter: FailureReporter = FailureReporter(
        handler = configuration.failures,
        kind = COMPONENT,
        name = configuration.name,
        log = log,
    )

    private val telemetry = SmtpTelemetry(configuration, log)

    private val renderer = MailRenderer(configuration.clock, configuration.entropy)

    private val admission = Admission()

    private val pool = SessionPool(
        settings = configuration.pool,
        opener = opener,
        timeSource = configuration.timeSource,
        listener = telemetry,
    )

    private val eviction: Job = scope.launch(reporter.coroutineHandler) { evicting() }

    private val sampling: Job? = configuration.meters?.let { scope.launch(reporter.coroutineHandler) { sampling() } }

    private val registration: ShutdownRegistration? = configuration.shutdown?.adopt(this)

    override val name: String get() = configuration.name

    override val state: StateFlow<MailClientState> = admission.state

    override suspend fun send(mail: Mail): SmtpSendResult {
        if (!admission.enter()) {
            telemetry.closedOnSend()
            return SmtpSendResult.Closed
        }
        try {
            val rendered = withContext(configuration.dispatcher) { renderer.render(mail) }
            return telemetry.sending(rendered) { delivered(rendered) }
        } finally {
            admission.leave()
        }
    }

    override suspend fun connect(): Outcome<Unit, SmtpFailure> {
        if (!admission.enter()) return Outcome.Failure(SmtpFailure.ConnectionFailed(NOT_OPEN))
        try {
            val limit = configuration.timeouts.attempt
            val outcome = withTimeoutOrNull(limit) { pool.connect() }
            return outcome ?: Outcome.Failure(SmtpFailure.TimedOut("The attempt exceeded $limit"))
        } finally {
            admission.leave()
        }
    }

    override suspend fun drain(timeout: Duration): Boolean {
        if (admission.drain()) telemetry.changed(MailClientState.Draining)
        return admission.awaitIdle(timeout)
    }

    override suspend fun close() {
        if (!admission.close()) return
        telemetry.changed(MailClientState.Closed)
        eviction.cancelAndJoin()
        sampling?.cancelAndJoin()
        pool.close()
        registration?.let { found -> (found as? ShutdownRegistration.Registered)?.unregister() }
    }

    override suspend fun check(): Health {
        val breakers = resilience.stages.filterIsInstance<CircuitBreaker>()
        val healths = breakers.map { breaker -> breaker.healthIndicator().check() } + telemetry.health(state.value)
        return healths.maxBy { health -> severityOf(health.status) }
    }

    override fun toString(): String = "SmtpClient(${configuration.name}, ${configuration.server}, ${state.value})"

    private fun severityOf(status: HealthStatus): Int = status.ordinal

    private suspend fun sampling() {
        try {
            while (true) {
                telemetry.gauges.sampled(pool)
                delay(SAMPLING_INTERVAL)
            }
        } finally {
            telemetry.gauges.forgotten()
        }
    }

    private suspend fun evicting() {
        while (true) {
            delay(configuration.pool.idleTimeout / 2)
            evictedOnce()
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun evictedOnce() {
        try {
            pool.evictIdle()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            reporter.report(failure)
        }
    }

    private suspend fun delivered(mail: RenderedMail): SmtpSendResult {
        val counter = AttemptCounter()
        val outcome = resilience.attempt {
            counter.started()
            deliveredOnce(mail)
        }
        return when (outcome) {
            is Outcome.Success -> outcome.value.resultOf(mail, counter.attempts)
            is Outcome.Failure -> failedWith(outcome.failure, counter.attempts)
        }
    }

    private suspend fun deliveredOnce(mail: RenderedMail): DeliveryOutcome.Delivered =
        when (val outcome = pool.deliver(mail)) {
            is DeliveryOutcome.Delivered -> outcome
            is DeliveryOutcome.Failed -> throw SmtpDeliveryException(outcome.failure)
        }

    private fun DeliveryOutcome.Delivered.resultOf(mail: RenderedMail, attempts: Int): SmtpSendResult =
        SmtpSendResult.Delivered(
            messageId = mail.messageId,
            accepted = accepted,
            rejected = rejected,
            attempts = attempts,
        )

    private fun failedWith(failure: CallFailure, attempts: Int): SmtpSendResult = when (failure) {
        is CallFailure.Rejected -> SmtpSendResult.Refused(failure.cause)
        is CallFailure.Failed -> resultOf(failureOf(failure.cause), attempts)
    }

    private fun failureOf(cause: Throwable): SmtpFailure {
        if (cause is SmtpDeliveryException) return cause.failure
        val timeout = cause as? CallTimeoutException ?: throw cause
        return SmtpFailure.TimedOut("The attempt exceeded ${timeout.timeout}")
    }

    private fun resultOf(failure: SmtpFailure, attempts: Int): SmtpSendResult {
        if (failure.isTransient) return SmtpSendResult.Failed(failure, attempts)
        return SmtpSendResult.Rejected(failure, attempts)
    }

    private companion object {
        private const val COMPONENT: String = "kourier-smtp"
        private const val NOT_OPEN: String = "the client is draining or closed"
        private val SAMPLING_INTERVAL: Duration = 5.seconds
    }
}
