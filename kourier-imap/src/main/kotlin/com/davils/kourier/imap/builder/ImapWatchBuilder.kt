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
 * Configures how mailboxes are watched.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ImapWatchBuilder internal constructor() : ValidatingBuilder<ImapWatch>() {
    override val subject: String get() = "imap watch"

    /**
     * How many mailboxes may be watched at once; each watch holds a connection of its own.
     *
     * @since 1.0.0
     */
    public var maxWatches: Int = DEFAULT_MAX_WATCHES

    /**
     * How long IDLE runs before it is renewed; RFC 2177 asks for at most 29 minutes.
     *
     * @since 1.0.0
     */
    public var renewAfter: Duration = DEFAULT_RENEW_AFTER

    /**
     * How often a server without IDLE is polled.
     *
     * @since 1.0.0
     */
    public var pollInterval: Duration = DEFAULT_POLL_INTERVAL

    /**
     * The first wait before a lost watch connects again.
     *
     * @since 1.0.0
     */
    public var reconnectDelay: Duration = DEFAULT_RECONNECT_DELAY

    /**
     * The longest wait before a lost watch connects again; the wait doubles up to it.
     *
     * @since 1.0.0
     */
    public var maxReconnectDelay: Duration = DEFAULT_MAX_RECONNECT_DELAY

    override fun assemble(): ImapWatch = ImapWatch(this)

    /**
     * The defaults of the builder.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default for maxWatches: 8.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_MAX_WATCHES: Int = 8

        /**
         * The default for renewAfter: 25 minutes.
         *
         * @since 1.0.0
         */
        public val DEFAULT_RENEW_AFTER: Duration = 25.minutes

        /**
         * The default for pollInterval: 1 minute.
         *
         * @since 1.0.0
         */
        public val DEFAULT_POLL_INTERVAL: Duration = 1.minutes

        /**
         * The default for reconnectDelay: 1 second.
         *
         * @since 1.0.0
         */
        public val DEFAULT_RECONNECT_DELAY: Duration = 1.seconds

        /**
         * The default for maxReconnectDelay: 1 minute.
         *
         * @since 1.0.0
         */
        public val DEFAULT_MAX_RECONNECT_DELAY: Duration = 1.minutes
    }
}
