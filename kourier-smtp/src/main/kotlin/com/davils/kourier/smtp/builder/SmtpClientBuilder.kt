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

package com.davils.kourier.smtp.builder

import com.davils.knot.failure.FailureHandler
import com.davils.knot.shutdown.Shutdown
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.core.EventBus
import com.davils.kontinuity.policy.Policy
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.random.SecureEntropy
import com.davils.kore.kheck.Logger
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * Configures an [com.davils.kourier.smtp.SmtpClient]; used by [com.davils.kourier.smtp.smtpClient].
 *
 * Only [server] is required. Every other setting has a safe default: a pool of four sessions, the timeouts of
 * [SmtpTimeoutsBuilder], a resilience policy of four attempts with exponential backoff, a circuit breaker and a time
 * limit per attempt, no logging, no metrics, no events and no tracing. The configuration is checked when the client is
 * built; an invalid one fails with a [com.davils.kore.core.validation.report.ValidationException].
 *
 * @since 1.0.0
 */
@DavilsDsl
public class SmtpClientBuilder internal constructor() : ValidatingBuilder<SmtpClientConfiguration>() {
    override val subject: String get() = "smtp client"

    /**
     * The name of the client, used in logs, metrics, events, failures and shutdown tasks; `smtp` by default.
     *
     * @since 1.0.0
     */
    public var name: String = DEFAULT_NAME

    /**
     * The server; required, set it with [server].
     *
     * @since 1.0.0
     */
    public var server: SmtpServer? = null

    /**
     * The credentials, or null to send without authentication.
     *
     * @since 1.0.0
     */
    public var credentials: MailCredentials? = null

    /**
     * The provider of the credentials, asked each time a session authenticates, or null for none. It takes the place of
     * [credentials], so a rotated password or token is used without a new client; setting both is refused.
     *
     * @since 2.1.0
     */
    public var credentialsProvider: CredentialsProvider? = null

    /**
     * The pool of sessions.
     *
     * @since 1.0.0
     */
    public var pool: SmtpPool = SmtpPoolBuilder().build()

    /**
     * The timeouts.
     *
     * @since 1.0.0
     */
    public var timeouts: SmtpTimeouts = SmtpTimeoutsBuilder().build()

    /**
     * The resilience policy each delivery runs through, or null for the default policy of Kourier.
     *
     * A policy of your own should retry only what [com.davils.kourier.smtp.resilience.smtpRetryableFailures] matches,
     * so that a permanent rejection is never sent twice.
     *
     * @since 1.0.0
     */
    public var resilience: Policy? = null

    /**
     * Where the metrics of the client are registered, or null for none.
     *
     * @since 1.0.0
     */
    public var meters: MeterRegistry? = null

    /**
     * Where the events of the client are published on [com.davils.kourier.smtp.SmtpTopics.EVENTS], or null for none.
     *
     * @since 1.0.0
     */
    public var events: EventBus? = null

    /**
     * The tracer of each delivery; [Tracer.None] by default.
     *
     * @since 1.0.0
     */
    public var tracer: Tracer = Tracer.None

    /**
     * The logger of kheck the client writes to; [Logger.None] by default. No content and no secret is ever logged.
     *
     * @since 1.0.0
     */
    public var logger: Logger = Logger.None

    /**
     * The failure handler of Knot that unexpected failures of the background work are reported to, or null to only
     * log them.
     *
     * @since 1.0.0
     */
    public var failures: FailureHandler? = null

    /**
     * The coordinated shutdown of Knot the client registers with when it is built, or null to manage it by hand.
     *
     * @since 1.0.0
     */
    public var shutdown: Shutdown? = null

    /**
     * Where CPU bound work runs: rendering mails and the delegated tasks of TLS handshakes; [Dispatchers.Default] by
     * default.
     *
     * @since 1.0.0
     */
    @Suppress("InjectDispatcher")
    public var dispatcher: CoroutineDispatcher = Dispatchers.Default

    /**
     * The time source of durations and the pool; [TimeSource.Monotonic] by default.
     *
     * @since 1.0.0
     */
    public var timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic

    /**
     * The clock of the `Date` header; [Clock.System] by default.
     *
     * @since 1.0.0
     */
    public var clock: Clock = Clock.System

    /**
     * The source of message ids, MIME boundaries and backoff jitter; [SecureEntropy] by default.
     *
     * @since 1.0.0
     */
    public var entropy: Entropy = SecureEntropy

    /**
     * Configures the server.
     *
     * @param block sets the server.
     * @since 1.0.0
     */
    public fun server(block: SmtpServerBuilder.() -> Unit) {
        server = nested(SmtpServerBuilder(), ::server, block) ?: return
    }

    /**
     * Configures the pool of sessions.
     *
     * @param block sets the pool.
     * @since 1.0.0
     */
    public fun pool(block: SmtpPoolBuilder.() -> Unit) {
        pool = nested(SmtpPoolBuilder(), ::pool, block) ?: return
    }

    /**
     * Configures the timeouts.
     *
     * @param block sets the timeouts.
     * @since 1.0.0
     */
    public fun timeouts(block: SmtpTimeoutsBuilder.() -> Unit) {
        timeouts = nested(SmtpTimeoutsBuilder(), ::timeouts, block) ?: return
    }

    override fun assemble(): SmtpClientConfiguration = SmtpClientConfiguration(this)

    /**
     * The defaults of the builder.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default name of a client.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_NAME: String = "smtp"
    }
}
