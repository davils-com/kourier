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

package com.davils.kourier.core.lifecycle

import com.davils.kollect.core.health.HealthIndicator
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/**
 * A mail client with a life cycle: it is open, then draining, then closed, and never goes back.
 *
 * Every client of Kourier is one, so the coordinated shutdown of Knot can drain and close it with
 * [com.davils.kourier.core.shutdown.mailClient]. All members are safe to call from any coroutine.
 *
 * @since 1.0.0
 */
public interface MailClient : HealthIndicator {
    /**
     * The name of the client, used in logs, metrics, events, failures and shutdown tasks.
     *
     * @since 1.0.0
     */
    public val name: String

    /**
     * The current state of the client.
     *
     * @since 1.0.0
     */
    public val state: StateFlow<MailClientState>

    /**
     * Stops taking new operations and waits until the operations in flight are done.
     *
     * Operations started after the call return a closed result. Draining twice waits again.
     *
     * @param timeout how long to wait for the operations in flight.
     * @return true if no operation was in flight when the call returned.
     * @since 1.0.0
     */
    public suspend fun drain(timeout: Duration): Boolean

    /**
     * Closes the client: ends every session politely where it can, stops the background work and releases every
     * connection. Operations in flight fail; closing twice does nothing.
     *
     * @since 1.0.0
     */
    public suspend fun close()
}
