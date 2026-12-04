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

import com.davils.kore.core.annotation.DavilsInternal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration

/**
 * Admits the operations of a [MailClient] while it is open and counts those in flight, so it can be drained.
 *
 * Safe for concurrent use. Shared by the Kourier modules; consumers must not use it.
 *
 * @since 1.0.0
 */
@DavilsInternal
public class Admission {
    private val mutableState = MutableStateFlow(MailClientState.Open)

    private val inFlight = MutableStateFlow(0)

    /**
     * The current state.
     *
     * @since 1.0.0
     */
    public val state: StateFlow<MailClientState> = mutableState.asStateFlow()

    /**
     * Admits an operation if the client is open; an admitted operation must call [leave] when it is done.
     *
     * @return true if the operation was admitted.
     * @since 1.0.0
     */
    public fun enter(): Boolean {
        inFlight.update { count -> count + 1 }
        if (mutableState.value == MailClientState.Open) return true
        leave()
        return false
    }

    /**
     * Ends an admitted operation.
     *
     * @since 1.0.0
     */
    public fun leave() {
        inFlight.update { count -> count - 1 }
    }

    /**
     * Moves an open client to [MailClientState.Draining].
     *
     * @return true if the state changed.
     * @since 1.0.0
     */
    public fun drain(): Boolean = mutableState.compareAndSet(
        expect = MailClientState.Open,
        update = MailClientState.Draining,
    )

    /**
     * Moves the client to [MailClientState.Closed].
     *
     * @return true if the client was not closed before.
     * @since 1.0.0
     */
    public fun close(): Boolean {
        val previous = mutableState.value
        mutableState.value = MailClientState.Closed
        return previous != MailClientState.Closed
    }

    /**
     * Waits until no operation is in flight.
     *
     * @param timeout how long to wait.
     * @return true if no operation was in flight in time.
     * @since 1.0.0
     */
    public suspend fun awaitIdle(timeout: Duration): Boolean =
        withTimeoutOrNull(timeout) { inFlight.first { count -> count == 0 } } != null
}
