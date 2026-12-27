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

import com.davils.kontinuity.core.CallTimeoutException
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpRecipientRejection
import com.davils.kourier.smtp.protocol.SmtpReply

private const val CLOSING: Int = 421

internal object SmtpFailures {
    fun isTransient(failure: Throwable): Boolean {
        val delivery = failure as? SmtpDeliveryException ?: return failure is CallTimeoutException
        return delivery.failure.isTransient
    }

    fun isServerTrouble(failure: Throwable): Boolean = isTransient(failure) && !isTroubleElsewhere(failure)

    fun isIgnored(failure: Throwable): Boolean = isPermanent(failure) || isTroubleElsewhere(failure)

    private fun isTroubleElsewhere(failure: Throwable): Boolean =
        isCredentialsTrouble(failure) || isMailTrouble(failure)

    private fun isCredentialsTrouble(failure: Throwable): Boolean {
        val expected = failure as? SmtpDeliveryException ?: return false
        return expected.failure is SmtpFailure.AuthenticationUnavailable
    }

    private fun isMailTrouble(failure: Throwable): Boolean {
        val replies = repliesToMail((failure as? SmtpDeliveryException)?.failure)
        return replies.isNotEmpty() && replies.none { reply -> reply.code == CLOSING }
    }

    private fun repliesToMail(failure: SmtpFailure?): List<SmtpReply> {
        val rejected = (failure as? SmtpFailure.RecipientsRejected)?.rejections.orEmpty()
        val refused = failure as? SmtpFailure.MessageRejected
        return rejected.map(SmtpRecipientRejection::reply) + listOfNotNull(refused?.reply)
    }

    private fun isPermanent(failure: Throwable): Boolean {
        val delivery = failure as? SmtpDeliveryException ?: return false
        return !delivery.failure.isTransient
    }
}
