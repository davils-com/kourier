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

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Duration

/**
 * How mailboxes are watched, built by [ImapWatchBuilder].
 *
 * @since 1.0.0
 */
public class ImapWatch internal constructor(builder: ImapWatchBuilder) : Validatable {
    /**
     * How many mailboxes may be watched at once; each watch holds a connection of its own.
     *
     * @since 1.0.0
     */
    public val maxWatches: Int = builder.maxWatches

    /**
     * How long IDLE runs before it is renewed; RFC 2177 asks for at most 29 minutes.
     *
     * @since 1.0.0
     */
    public val renewAfter: Duration = builder.renewAfter

    /**
     * How often a server without IDLE is polled.
     *
     * @since 1.0.0
     */
    public val pollInterval: Duration = builder.pollInterval

    /**
     * The first wait before a lost watch connects again.
     *
     * @since 1.0.0
     */
    public val reconnectDelay: Duration = builder.reconnectDelay

    /**
     * The longest wait before a lost watch connects again; the wait doubles up to it.
     *
     * @since 1.0.0
     */
    public val maxReconnectDelay: Duration = builder.maxReconnectDelay

    override fun ValidationScope.validate() {
        checkRange(::maxWatches, maxWatches.toLong(), 1L..Int.MAX_VALUE)
        checkDuration(::renewAfter, renewAfter)
        checkDuration(::pollInterval, pollInterval)
        checkDuration(::reconnectDelay, reconnectDelay)
        checkDuration(::maxReconnectDelay, maxReconnectDelay)
    }

    override fun toString(): String = "ImapWatch(maxWatches=$maxWatches, renewAfter=$renewAfter, " +
        "pollInterval=$pollInterval, reconnectDelay=$reconnectDelay, maxReconnectDelay=$maxReconnectDelay)"
}
