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

import com.davils.kontinuity.core.CallTimeoutException
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.resilience.ImapOperationException

internal object Outcomes {
    fun failed(cause: Throwable, attempts: Int): ImapResult<Nothing> {
        val failure = failureOf(cause)
        if (failure.isTransient) return ImapResult.Failed(failure, attempts)
        return ImapResult.Rejected(failure, attempts)
    }

    private fun failureOf(cause: Throwable): ImapFailure {
        if (cause is ImapOperationException) return cause.failure
        val timeout = cause as? CallTimeoutException ?: throw cause
        return ImapFailure.TimedOut("The attempt exceeded ${timeout.timeout}")
    }
}
