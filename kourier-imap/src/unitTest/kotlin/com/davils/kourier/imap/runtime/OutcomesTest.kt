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

import com.davils.kontinuity.core.CallFailure
import com.davils.kontinuity.core.attempt
import com.davils.kontinuity.timelimiter.timeLimiter
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.resilience.ImapOperationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val ATTEMPTS: Int = 3

class OutcomesTest : FunSpec({
    context("failed attempts") {
        test("are failed while transient and rejected otherwise") {
            Outcomes.failed(ImapOperationException(ImapFailure.ConnectionLost("x")), ATTEMPTS) shouldBe
                ImapResult.Failed(ImapFailure.ConnectionLost("x"), ATTEMPTS)
            Outcomes.failed(ImapOperationException(ImapFailure.TlsUnavailable), 1) shouldBe
                ImapResult.Rejected(ImapFailure.TlsUnavailable, 1)
        }

        test("time out when the time limiter stopped them") {
            val limiter = timeLimiter("limited") { timeout = 1.milliseconds }
            val outcome = limiter.attempt { delay(1.seconds) }
            val failure = outcome.shouldBeInstanceOf<Outcome.Failure<CallFailure>>().failure
            val cause = failure.shouldBeInstanceOf<CallFailure.Failed>().cause

            val failed = Outcomes.failed(cause, 1).shouldBeInstanceOf<ImapResult.Failed>()
            failed.failure.shouldBeInstanceOf<ImapFailure.TimedOut>()
        }

        test("let programming errors through") {
            shouldThrow<IllegalStateException> { Outcomes.failed(IllegalStateException("bug"), 1) }
        }
    }
})
