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

package com.davils.kourier.imap.builder

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Configures the pool of IMAP sessions: how many sessions run at once and how long one is kept.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ImapPoolBuilder internal constructor() : ValidatingBuilder<ImapPool>() {
    override val subject: String get() = "imap pool"

    /**
     * How many sessions may be open at once; at least 1. Operations beyond it wait for a session.
     *
     * @since 1.0.0
     */
    public var maxSessions: Int = DEFAULT_MAX_SESSIONS

    /**
     * How long a session may wait unused before it is closed.
     *
     * @since 1.0.0
     */
    public var idleTimeout: Duration = DEFAULT_IDLE_TIMEOUT

    /**
     * How long a session may live before it is replaced, however busy it is.
     *
     * @since 1.0.0
     */
    public var maxLifetime: Duration = DEFAULT_MAX_LIFETIME

    /**
     * How long a session may wait before it is checked with NOOP the next time it is used.
     *
     * @since 1.0.0
     */
    public var validateAfter: Duration = DEFAULT_VALIDATE_AFTER

    override fun assemble(): ImapPool = ImapPool(this)

    /**
     * The defaults of the builder.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default for maxSessions: 4.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_MAX_SESSIONS: Int = 4

        /**
         * The default for idleTimeout.
         *
         * @since 1.0.0
         */
        public val DEFAULT_IDLE_TIMEOUT: Duration = 1.minutes

        /**
         * The default for maxLifetime.
         *
         * @since 1.0.0
         */
        public val DEFAULT_MAX_LIFETIME: Duration = 30.minutes

        /**
         * The default for validateAfter.
         *
         * @since 1.0.0
         */
        public val DEFAULT_VALIDATE_AFTER: Duration = 10.seconds
    }
}
