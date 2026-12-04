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

package com.davils.kourier.smtp.builder

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kourier.smtp.SmtpViolationCodes
import kotlin.time.Duration

/**
 * The pool of SMTP sessions, built by [SmtpPoolBuilder].
 *
 * @since 1.0.0
 */
public class SmtpPool internal constructor(builder: SmtpPoolBuilder) : Validatable {
    /**
     * How many sessions may be open at once; at least 1. Operations beyond it wait for a session.
     *
     * @since 1.0.0
     */
    public val maxSessions: Int = builder.maxSessions

    /**
     * How many mails one session sends before it is replaced; at least 1.
     *
     * @since 1.0.0
     */
    public val maxMessagesPerSession: Int = builder.maxMessagesPerSession

    /**
     * How long a session may wait unused before it is closed.
     *
     * @since 1.0.0
     */
    public val idleTimeout: Duration = builder.idleTimeout

    /**
     * How long a session may live before it is replaced, however busy it is.
     *
     * @since 1.0.0
     */
    public val maxLifetime: Duration = builder.maxLifetime

    /**
     * How long a session may wait before it is checked with NOOP the next time it is used.
     *
     * @since 1.0.0
     */
    public val validateAfter: Duration = builder.validateAfter

    override fun ValidationScope.validate() {
        checkAtLeastOne(::maxSessions, maxSessions, SmtpViolationCodes.INVALID_POOL_SIZE)
        checkAtLeastOne(
            property = ::maxMessagesPerSession,
            value = maxMessagesPerSession,
            code = SmtpViolationCodes.INVALID_MESSAGES_PER_SESSION,
        )
        checkDuration(::idleTimeout, idleTimeout)
        checkDuration(::maxLifetime, maxLifetime)
        checkDuration(::validateAfter, validateAfter)
    }

    override fun toString(): String = "SmtpPool(maxSessions=$maxSessions, " +
        "maxMessagesPerSession=$maxMessagesPerSession, idleTimeout=$idleTimeout, maxLifetime=$maxLifetime, " +
        "validateAfter=$validateAfter)"
}
