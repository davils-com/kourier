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

package com.davils.kourier.imap.watch

import com.davils.kourier.imap.session.ImapSession
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.incrementAndFetch

@OptIn(ExperimentalAtomicApi::class)
internal class WatchRegistry(private val limit: Int) {
    private val active = AtomicInt(0)

    private val closed = AtomicBoolean(false)

    private val sessions: MutableSet<ImapSession> = ConcurrentHashMap.newKeySet()

    val count: Int get() = active.load()

    val isOpen: Boolean get() = !closed.load()

    fun enter(): Boolean {
        if (active.incrementAndFetch() <= limit) return true
        active.decrementAndFetch()
        return false
    }

    fun leave() {
        active.decrementAndFetch()
    }

    suspend fun <T> guarded(session: ImapSession, block: suspend () -> T): T = coroutineScope {
        sessions += session
        val guard = launch {
            try {
                awaitCancellation()
            } finally {
                session.close()
            }
        }
        try {
            block()
        } finally {
            guard.cancel()
            sessions -= session
        }
    }

    fun close() {
        closed.store(true)
        sessions.forEach(ImapSession::close)
    }
}
