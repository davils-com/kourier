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

import com.davils.kontinuity.core.filter.FailureFilter
import com.davils.kontinuity.core.filter.failures

/**
 * The failures of an operation that are worth another attempt: transient failures of the connection and
 * timeouts. A write whose result is unknown is never retried. A resilience policy of your own retries with this filter,
 * so a permanent rejection is
 * never repeated.
 *
 * @since 1.0.0
 */
public val imapRetryableFailures: FailureFilter = failures { recordIf(ImapFailures::isTransient) }

/**
 * The failures a circuit breaker counts against the server: the transient ones. Permanent rejections and credentials
 * that could not be fetched, which say nothing about the health of the server, are ignored.
 *
 * @since 1.0.0
 */
public val imapRecordedFailures: FailureFilter = failures {
    recordIf(ImapFailures::isServerTrouble)
    ignoreIf(ImapFailures::isIgnored)
}
