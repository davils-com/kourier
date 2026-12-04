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

package com.davils.kourier.imap.resilience

import com.davils.konfetti.core.bus.Entropy
import com.davils.kontinuity.circuitbreaker.circuitBreaker
import com.davils.kontinuity.circuitbreaker.countBased
import com.davils.kontinuity.core.Environment
import com.davils.kontinuity.core.backoff.Jitter
import com.davils.kontinuity.core.backoff.exponential
import com.davils.kontinuity.core.backoff.fixed
import com.davils.kontinuity.core.backoff.jittered
import com.davils.kontinuity.core.environment
import com.davils.kontinuity.policy.Policy
import com.davils.kontinuity.policy.resilience
import com.davils.kontinuity.retry.retry
import com.davils.kontinuity.timelimiter.timeLimiter
import com.davils.kourier.imap.builder.ImapClientConfiguration
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal object DefaultResilience {
    const val ATTEMPTS: Int = 4

    const val WINDOW: Int = 20

    const val MINIMUM_CALLS: Int = 10

    val INITIAL_DELAY: Duration = 1.seconds

    val MAX_DELAY: Duration = 30.seconds

    val OPEN_INTERVAL: Duration = 30.seconds

    fun of(configuration: ImapClientConfiguration): Policy {
        val environment = environmentOf(configuration)
        val name = configuration.name
        val retry = retry(name, environment) {
            maxAttempts = ATTEMPTS
            backoff = exponential(initial = INITIAL_DELAY, maximum = MAX_DELAY).jittered(Jitter.Equal)
            failures = imapRetryableFailures
        }
        val breaker = circuitBreaker(name, environment) {
            slidingWindow = countBased(WINDOW)
            minimumNumberOfCalls = MINIMUM_CALLS
            waitInOpenState = fixed(OPEN_INTERVAL)
            slowCallDurationThreshold = configuration.timeouts.attempt
            failures = imapRecordedFailures
        }
        val limiter = timeLimiter(name, environment) { timeout = configuration.timeouts.attempt }
        return resilience(name, environment) {
            retry(retry)
            circuitBreaker(breaker)
            timeLimiter(limiter)
        }
    }

    private fun environmentOf(configuration: ImapClientConfiguration): Environment = environment {
        timeSource = configuration.timeSource
        entropy = Entropy(configuration.entropy::nextLong)
        tracer = configuration.tracer
        configuration.meters?.let(::meters)
        configuration.events?.let(::events)
    }
}
