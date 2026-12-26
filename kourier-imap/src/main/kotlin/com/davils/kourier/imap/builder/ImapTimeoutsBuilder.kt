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
 * Configures the timeouts of an IMAP client; every timeout must be positive.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ImapTimeoutsBuilder internal constructor() : ValidatingBuilder<ImapTimeouts>() {
    override val subject: String get() = "imap timeouts"

    /**
     * How long connecting and the TLS handshake may take each.
     *
     * @since 1.0.0
     */
    public var connect: Duration = DEFAULT_CONNECT

    /**
     * How long the server may take to answer a command.
     *
     * @since 1.0.0
     */
    public var command: Duration = DEFAULT_COMMAND

    /**
     * How long the server may take to send a literal, such as a whole message.
     *
     * @since 1.0.0
     */
    public var transfer: Duration = DEFAULT_TRANSFER

    /**
     * How long one attempt may take in all; the time limit of the default resilience policy.
     *
     * @since 1.0.0
     */
    public var attempt: Duration = DEFAULT_ATTEMPT

    /**
     * How long the provider of the credentials may take, the token of OAuth 2.0 included.
     *
     * @since 2.1.0
     */
    public var credentials: Duration = DEFAULT_CREDENTIALS

    override fun assemble(): ImapTimeouts = ImapTimeouts(this)

    /**
     * The defaults of the builder.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default for connect.
         *
         * @since 1.0.0
         */
        public val DEFAULT_CONNECT: Duration = 10.seconds

        /**
         * The default for command.
         *
         * @since 1.0.0
         */
        public val DEFAULT_COMMAND: Duration = 1.minutes

        /**
         * The default for transfer.
         *
         * @since 1.0.0
         */
        public val DEFAULT_TRANSFER: Duration = 5.minutes

        /**
         * The default for attempt.
         *
         * @since 1.0.0
         */
        public val DEFAULT_ATTEMPT: Duration = 10.minutes

        /**
         * The default for credentials.
         *
         * @since 2.1.0
         */
        public val DEFAULT_CREDENTIALS: Duration = 10.seconds
    }
}
