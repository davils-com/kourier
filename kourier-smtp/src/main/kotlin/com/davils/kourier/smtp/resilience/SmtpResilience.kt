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

import com.davils.kontinuity.core.filter.FailureFilter
import com.davils.kontinuity.core.filter.failures

/**
 * The failures of a delivery that are worth another attempt: transient failures of the connection, timeouts and
 * replies of the 4xx class. A resilience policy of your own retries with this filter, so a permanent rejection is
 * never sent twice.
 *
 * @since 1.0.0
 */
public val smtpRetryableFailures: FailureFilter = failures { recordIf(SmtpFailures::isTransient) }

/**
 * The failures a circuit breaker counts against the server: the transient ones. Permanent rejections, credentials that
 * could not be fetched and a mail the server puts off for its recipients or its content, such as by greylisting, say
 * nothing about the health of the server and are ignored. A 421 counts, because the server then closes.
 *
 * @since 1.0.0
 */
public val smtpRecordedFailures: FailureFilter = failures {
    recordIf(SmtpFailures::isServerTrouble)
    ignoreIf(SmtpFailures::isIgnored)
}
