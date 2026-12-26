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

package com.davils.kourier.imap.builder

import com.davils.knot.failure.FailureHandler
import com.davils.knot.shutdown.Shutdown
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.core.EventBus
import com.davils.kontinuity.core.InstanceName
import com.davils.kontinuity.policy.Policy
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kore.kheck.Logger
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.validation.MailViolations
import com.davils.kourier.core.validation.checkCredentials
import com.davils.kourier.core.validation.checkCredentialsProvider
import com.davils.kourier.imap.ImapViolationCodes
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * The checked configuration of an SMTP client, built by [ImapClientBuilder].
 *
 * @since 1.0.0
 */
@OptIn(DavilsInternal::class)
public class ImapClientConfiguration internal constructor(builder: ImapClientBuilder) : Validatable {
    private val declaredServer: ImapServer? = builder.server

    /**
     * The name of the client.
     *
     * @since 1.0.0
     */
    public val name: String = builder.name

    /**
     * The server.
     *
     * @since 1.0.0
     */
    public val server: ImapServer get() = checkNotNull(declaredServer) { "The configuration was not validated" }

    /**
     * The credentials, or null for none.
     *
     * @since 1.0.0
     */
    public val credentials: MailCredentials? = builder.credentials

    /**
     * The provider of the credentials, or null for none.
     *
     * @since 2.1.0
     */
    public val credentialsProvider: CredentialsProvider? = builder.credentialsProvider

    /**
     * The pool of sessions.
     *
     * @since 1.0.0
     */
    public val pool: ImapPool = builder.pool

    /**
     * The timeouts.
     *
     * @since 1.0.0
     */
    public val timeouts: ImapTimeouts = builder.timeouts

    /**
     * The watches of mailboxes.
     *
     * @since 1.0.0
     */
    public val watch: ImapWatch = builder.watch

    /**
     * The limits.
     *
     * @since 1.0.0
     */
    public val limits: ImapLimits = builder.limits

    /**
     * The resilience policy, or null for the default policy.
     *
     * @since 1.0.0
     */
    public val resilience: Policy? = builder.resilience

    /**
     * The registry of the metrics, or null for none.
     *
     * @since 1.0.0
     */
    public val meters: MeterRegistry? = builder.meters

    /**
     * The event bus, or null for none.
     *
     * @since 1.0.0
     */
    public val events: EventBus? = builder.events

    /**
     * The tracer.
     *
     * @since 1.0.0
     */
    public val tracer: Tracer = builder.tracer

    /**
     * The logger.
     *
     * @since 1.0.0
     */
    public val logger: Logger = builder.logger

    /**
     * The failure handler, or null for none.
     *
     * @since 1.0.0
     */
    public val failures: FailureHandler? = builder.failures

    /**
     * The coordinated shutdown, or null for none.
     *
     * @since 1.0.0
     */
    public val shutdown: Shutdown? = builder.shutdown

    /**
     * The dispatcher of CPU bound work.
     *
     * @since 1.0.0
     */
    public val dispatcher: CoroutineDispatcher = builder.dispatcher

    /**
     * The time source.
     *
     * @since 1.0.0
     */
    public val timeSource: TimeSource.WithComparableMarks = builder.timeSource

    /**
     * The clock.
     *
     * @since 1.0.0
     */
    public val clock: Clock = builder.clock

    /**
     * The source of randomness.
     *
     * @since 1.0.0
     */
    public val entropy: Entropy = builder.entropy

    override fun ValidationScope.validate() {
        if (InstanceName.ofOrNull(name) == null) {
            fail(::name, NAME_RULE, ImapViolationCodes.INVALID_NAME)
        }
        if (declaredServer == null) fail(::server, "is required", ViolationCode.REQUIRED)
        credentials?.let { declared ->
            checkCredentials(
                property = ::credentials,
                credentials = declared,
                security = declaredServer?.security,
                codes = CODES,
            )
        }
        if (credentialsProvider != null) checkProvider()
    }

    /**
     * Renders the settings; credentials are masked.
     *
     * @return the rendered configuration.
     * @since 1.0.0
     */
    override fun toString(): String = "ImapClientConfiguration(name=$name, server=${declaredServer ?: NO_SERVER}, " +
        "credentials=${credentialsText()}, pool=$pool, timeouts=$timeouts, watch=$watch, limits=$limits)"

    private fun ValidationScope.checkProvider() {
        checkCredentialsProvider(property = ::credentialsProvider, security = declaredServer?.security, codes = CODES)
        if (credentials == null) return
        fail(::credentialsProvider, PROVIDER_RULE, ImapViolationCodes.AMBIGUOUS_CREDENTIALS)
    }

    private fun credentialsText(): String {
        val fixed = credentials?.toString()
        return fixed ?: PROVIDED.takeIf { credentialsProvider != null } ?: NO_CREDENTIALS
    }

    private companion object {
        private const val NAME_RULE: String =
            "must be lower case letters, digits and single '-' or '_', at most 128 characters"
        private const val PROVIDER_RULE: String = "takes the place of fixed credentials, so only one of them is set"
        private const val PROVIDED: String = "provider"
        private const val NO_SERVER: String = "none"
        private const val NO_CREDENTIALS: String = "none"
        private val CODES: MailViolations = ImapViolations.CODES
    }
}
