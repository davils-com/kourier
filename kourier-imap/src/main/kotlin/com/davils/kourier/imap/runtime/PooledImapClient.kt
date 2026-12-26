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

package com.davils.kourier.imap.runtime

import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.kollect.core.health.Health
import com.davils.kontinuity.circuitbreaker.CircuitBreaker
import com.davils.kontinuity.circuitbreaker.healthIndicator
import com.davils.kontinuity.core.CallFailure
import com.davils.kontinuity.core.attempt
import com.davils.kontinuity.policy.Policy
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.failure.FailureReporter
import com.davils.kourier.core.lifecycle.Admission
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.core.shutdown.adopt
import com.davils.kourier.imap.ImapClient
import com.davils.kourier.imap.ImapMailbox
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.action.ImapAction
import com.davils.kourier.imap.action.MailboxActions
import com.davils.kourier.imap.action.ReadActions
import com.davils.kourier.imap.builder.ImapClientConfiguration
import com.davils.kourier.imap.mailbox.ImapMailboxInfo
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.pool.SessionPool
import com.davils.kourier.imap.resilience.ImapOperationException
import com.davils.kourier.imap.session.SessionOpening
import com.davils.kourier.imap.telemetry.ImapTelemetry
import com.davils.kourier.imap.watch.WatchRegistry
import com.davils.kourier.imap.watch.Watcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@OptIn(DavilsInternal::class)
internal class PooledImapClient(
    private val configuration: ImapClientConfiguration,
    private val resilience: Policy,
    private val reads: ReadActions,
    scope: CoroutineScope,
    private val opener: suspend () -> SessionOpening,
) : ImapClient {
    private val log: LogWriter = LogWriter(configuration.logger).child(configuration.name)

    private val reporter: FailureReporter = FailureReporter(
        handler = configuration.failures,
        kind = COMPONENT,
        name = configuration.name,
        log = log,
    )

    private val telemetry = ImapTelemetry(configuration, log)

    private val admission = Admission()

    private val watches = WatchRegistry(configuration.watch.maxWatches)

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

    override suspend fun mailboxes(): ImapResult<List<ImapMailboxInfo>> = run(MailboxActions.list())

    override suspend fun create(mailbox: ImapMailboxName): ImapResult<Unit> = run(
        MailboxActions.create(mailbox),
    )

    override suspend fun delete(mailbox: ImapMailboxName): ImapResult<Unit> = run(
        MailboxActions.delete(mailbox),
    )

    override suspend fun rename(from: ImapMailboxName, to: ImapMailboxName): ImapResult<Unit> =
        run(MailboxActions.rename(from, to))

    override fun mailbox(name: ImapMailboxName): ImapMailbox = PooledImapMailbox(name, this, reads)

    override suspend fun connect(): Outcome<Unit, ImapFailure> {
        if (!admission.enter()) return Outcome.Failure(ImapFailure.ConnectionFailed(NOT_OPEN))
        try {
            val limit = configuration.timeouts.attempt
            val outcome = withTimeoutOrNull(limit) { pool.connect() }
            return outcome ?: Outcome.Failure(ImapFailure.TimedOut("The attempt exceeded $limit"))
        } finally {
            admission.leave()
        }
    }

    override suspend fun drain(timeout: Duration): Boolean {
        if (admission.drain()) telemetry.changed(MailClientState.Draining)
        watches.close()
        return admission.awaitIdle(timeout)
    }

    override suspend fun close() {
        if (!admission.close()) return
        telemetry.changed(MailClientState.Closed)
        watches.close()
        eviction.cancelAndJoin()
        sampling?.cancelAndJoin()
        pool.close()
        registration?.let { found -> (found as? ShutdownRegistration.Registered)?.unregister() }
    }

    override suspend fun check(): Health {
        val breakers = resilience.stages.filterIsInstance<CircuitBreaker>()
        val healths = breakers.map { breaker -> breaker.healthIndicator().check() } + telemetry.health(state.value)
        return healths.maxBy { health -> health.status.ordinal }
    }

    override fun toString(): String = "ImapClient(${configuration.name}, ${configuration.server}, ${state.value})"

    fun watcher(mailbox: ImapMailboxName): Watcher = Watcher(
        mailbox = mailbox,
        settings = configuration.watch,
        opener = opener,
        registry = watches,
        listener = telemetry,
    )

    suspend fun <T> run(action: ImapAction<T>): ImapResult<T> {
        if (!admission.enter()) {
            telemetry.closedOn(action.operation)
            return ImapResult.Closed
        }
        try {
            return telemetry.running(action.operation, action.mailbox) { attempted(action) }
        } finally {
            admission.leave()
        }
    }

    private suspend fun sampling() {
        try {
            while (true) {
                telemetry.gauges.sampled(pool, watches)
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

    private suspend fun <T> attempted(action: ImapAction<T>): ImapResult<T> {
        val counter = AttemptCounter()
        val outcome = resilience.attempt {
            counter.started()
            once(action)
        }
        return when (outcome) {
            is Outcome.Success -> ImapResult.Success(outcome.value, counter.attempts)
            is Outcome.Failure -> failedWith(outcome.failure, counter.attempts)
        }
    }

    private suspend fun <T> once(action: ImapAction<T>): T = when (val outcome = pool.run(action)) {
        is ActionOutcome.Done -> outcome.value
        is ActionOutcome.Failed -> throw ImapOperationException(outcome.failure)
    }

    private fun failedWith(failure: CallFailure, attempts: Int): ImapResult<Nothing> = when (failure) {
        is CallFailure.Rejected -> ImapResult.Refused(failure.cause)
        is CallFailure.Failed -> Outcomes.failed(failure.cause, attempts)
    }

    private companion object {
        private const val COMPONENT: String = "kourier-imap"
        private const val NOT_OPEN: String = "the client is draining or closed"
        private val SAMPLING_INTERVAL: Duration = 5.seconds
    }
}
