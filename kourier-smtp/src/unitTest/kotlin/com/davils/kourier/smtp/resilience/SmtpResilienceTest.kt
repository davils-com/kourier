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

package com.davils.kourier.smtp.resilience

import com.davils.kontinuity.core.filter.FailureVerdict
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpRecipientRejection
import com.davils.kourier.smtp.protocol.SmtpReply
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val CLOSING: Int = 421
private const val MAILBOX_BUSY: Int = 450
private val transient = SmtpDeliveryException(SmtpFailure.ConnectionLost("reset"))
private val unfetched = SmtpDeliveryException(
    SmtpFailure.AuthenticationUnavailable("the credentials could not be fetched", isTransient = true),
)
private val permanent = SmtpDeliveryException(SmtpFailure.TlsUnavailable)

private fun reply(code: Int): SmtpReply = SmtpReply(code, listOf("later"))

private fun recipients(vararg replies: SmtpReply): SmtpFailure = SmtpFailure.RecipientsRejected(
    replies.map { reply -> SmtpRecipientRejection(MailAddress("a@example.com"), reply) },
)

class SmtpResilienceTest : FunSpec({
    context("the retry filter") {
        test("repeats transient failures only") {
            smtpRetryableFailures.verdictOf(transient) shouldBe FailureVerdict.Recorded
            smtpRetryableFailures.verdictOf(permanent) shouldNotBe FailureVerdict.Recorded
            smtpRetryableFailures.verdictOf(IllegalStateException("bug")) shouldNotBe FailureVerdict.Recorded
        }
    }

    context("the circuit breaker filter") {
        test("records transient failures and ignores permanent ones") {
            smtpRecordedFailures.verdictOf(transient) shouldBe FailureVerdict.Recorded
            smtpRecordedFailures.verdictOf(permanent) shouldBe FailureVerdict.Ignored
        }

        test("ignores credentials that could not be fetched, which are retried all the same") {
            smtpRecordedFailures.verdictOf(unfetched) shouldBe FailureVerdict.Ignored
            smtpRetryableFailures.verdictOf(unfetched) shouldBe FailureVerdict.Recorded
        }

        test("ignores a mail put off for its recipients or its content, unless the server closes") {
            val putOff = reply(MAILBOX_BUSY)
            val closing = reply(CLOSING)
            listOf(recipients(putOff), SmtpFailure.MessageRejected(putOff)).forEach { failure ->
                smtpRecordedFailures.verdictOf(SmtpDeliveryException(failure)) shouldBe FailureVerdict.Ignored
                smtpRetryableFailures.verdictOf(SmtpDeliveryException(failure)) shouldBe FailureVerdict.Recorded
            }
            val failures = listOf(
                recipients(putOff, closing),
                SmtpFailure.MessageRejected(closing),
                SmtpFailure.SenderRejected(putOff),
                SmtpFailure.ServiceUnavailable(putOff),
            )
            failures.forEach { failure ->
                smtpRecordedFailures.verdictOf(SmtpDeliveryException(failure)) shouldBe FailureVerdict.Recorded
            }
        }
    }

    context("the delivery exception") {
        test("is named after the kind of failure") {
            transient.message shouldBe "ConnectionLost"
        }
    }
})
