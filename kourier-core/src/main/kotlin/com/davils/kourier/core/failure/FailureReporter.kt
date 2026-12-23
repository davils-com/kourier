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

package com.davils.kourier.core.failure

import com.davils.knot.failure.FailureHandler
import com.davils.knot.failure.FailureOrigin
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.failure.isolated
import com.davils.kore.kheck.LogLevel
import com.davils.kourier.core.log.LogWriter
import kotlinx.coroutines.CoroutineExceptionHandler

/**
 * Reports the unexpected failures of a Kourier component, such as a background job of a pool that throws, to a
 * [FailureHandler] of Knot and logs them at [LogLevel.Error].
 *
 * Expected failures of mail operations are results, never reports. Without a handler, a failure is only logged.
 * Reporting never throws. Shared by the Kourier modules; consumers must not use it.
 *
 * @property handler the failure handler, or null for none.
 * @property kind the kind of the component, such as `kourier-smtp`.
 * @property name the name of the component, such as the name of the client.
 * @param log where the failures are logged.
 * @since 1.0.0
 */
@DavilsInternal
public class FailureReporter(
    public val handler: FailureHandler?,
    public val kind: String,
    public val name: String,
    log: LogWriter,
) {
    private val log: LogWriter = log.child("failure")

    private val origin: FailureOrigin = FailureOrigin.Component(kind = kind, name = name)

    /**
     * Handles a failure that escapes a coroutine of the component by reporting it.
     *
     * @since 1.0.0
     */
    public val coroutineHandler: CoroutineExceptionHandler = CoroutineExceptionHandler { _, cause -> report(cause) }

    /**
     * Reports [cause] without waiting for the sinks of the handler.
     *
     * @param cause the unexpected failure.
     * @since 1.0.0
     */
    public fun report(cause: Throwable) {
        log.write(LogLevel.Error) {
            field(name = "component", value = name)
            field(name = "failure", value = cause::class.simpleName)
            cause(cause)
            "An unexpected failure occurred"
        }
        val target = handler ?: return
        isolated { target.submit(cause, origin) }
    }
}
