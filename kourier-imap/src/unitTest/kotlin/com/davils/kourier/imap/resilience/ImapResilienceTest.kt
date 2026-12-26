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

import com.davils.kontinuity.core.CallTimeoutException
import com.davils.kontinuity.core.InstanceName
import com.davils.kontinuity.core.filter.FailureVerdict
import com.davils.kourier.imap.outcome.ImapFailure
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.time.Duration.Companion.seconds

private val transient = ImapOperationException(ImapFailure.ConnectionLost("reset"))
private val unfetched = ImapOperationException(
    ImapFailure.AuthenticationUnavailable("the credentials could not be fetched", isTransient = true),
)
private val permanent = ImapOperationException(ImapFailure.TlsUnavailable)

private val timedOut = CallTimeoutException(instance = InstanceName.of("imap"), timeout = 1.seconds)

class ImapResilienceTest : FunSpec({
    context("the retry filter") {
        test("repeats transient failures only") {
            imapRetryableFailures.verdictOf(transient) shouldBe FailureVerdict.Recorded
            imapRetryableFailures.verdictOf(permanent) shouldNotBe FailureVerdict.Recorded
            imapRetryableFailures.verdictOf(IllegalStateException("bug")) shouldNotBe FailureVerdict.Recorded
            imapRetryableFailures.verdictOf(timedOut) shouldBe FailureVerdict.Recorded
            imapRecordedFailures.verdictOf(IllegalStateException("bug")) shouldNotBe FailureVerdict.Ignored
        }
    }

    context("the circuit breaker filter") {
        test("records transient failures and ignores permanent ones") {
            imapRecordedFailures.verdictOf(transient) shouldBe FailureVerdict.Recorded
            imapRecordedFailures.verdictOf(permanent) shouldBe FailureVerdict.Ignored
        }

        test("ignores credentials that could not be fetched, which are retried all the same") {
            imapRecordedFailures.verdictOf(unfetched) shouldBe FailureVerdict.Ignored
            imapRetryableFailures.verdictOf(unfetched) shouldBe FailureVerdict.Recorded
        }
    }

    context("the operation exception") {
        test("is named after the kind of failure") {
            transient.message shouldBe "ConnectionLost"
        }
    }
})
