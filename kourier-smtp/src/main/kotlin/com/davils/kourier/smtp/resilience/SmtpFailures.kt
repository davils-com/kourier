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

internal object SmtpFailures {
    fun isTransient(failure: Throwable): Boolean {
        val delivery = failure as? SmtpDeliveryException ?: return failure is CallTimeoutException
        return delivery.failure.isTransient
    }

    fun isServerTrouble(failure: Throwable): Boolean = isTransient(failure) && !isCredentialsTrouble(failure)

    fun isIgnored(failure: Throwable): Boolean = isPermanent(failure) || isCredentialsTrouble(failure)

    private fun isCredentialsTrouble(failure: Throwable): Boolean {
        val expected = failure as? SmtpDeliveryException ?: return false
        return expected.failure is SmtpFailure.AuthenticationUnavailable
    }

    private fun isPermanent(failure: Throwable): Boolean {
        val delivery = failure as? SmtpDeliveryException ?: return false
        return !delivery.failure.isTransient
    }
}
