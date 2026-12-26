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

@file:OptIn(DavilsInternal::class)

package com.davils.kourier.imap.pool

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.action.ImapAction
import com.davils.kourier.imap.builder.ImapPool
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.session.Failures
import com.davils.kourier.imap.session.SessionOpening
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.IOException
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.minusAssign
import kotlin.concurrent.atomics.plusAssign
import kotlin.time.TimeSource

@OptIn(ExperimentalAtomicApi::class)
internal class SessionPool(
    private val settings: ImapPool,
    private val opener: suspend () -> SessionOpening,
    private val timeSource: TimeSource.WithComparableMarks,
    private val listener: PoolListener,
) {
    private val permits = Semaphore(settings.maxSessions)

    private val lock = Mutex()

    private val idle = ArrayDeque<PooledSession>()

    private val idleCount = AtomicInt(0)

    private val closed = AtomicBoolean(false)

    val activeSessions: Int get() = settings.maxSessions - permits.availablePermits

    val idleSessions: Int get() = idleCount.load()

    suspend fun <T> run(action: ImapAction<T>): ActionOutcome<T> = permits.withPermit {
        when (val borrowing = borrow(action.mailbox)) {
            is Borrowing.Ready -> runOn(borrowing.pooled, action)
            is Borrowing.Refused -> ActionOutcome.Failed(borrowing.failure)
        }
    }

    suspend fun connect(): Outcome<Unit, ImapFailure> = permits.withPermit {
        val isFull = activeSessions + idleSessions > settings.maxSessions
        if (isFull) takeIdle(mailbox = null)?.let { pooled -> discard(pooled) }
        when (val borrowing = opened()) {
            is Borrowing.Ready -> verified(borrowing.pooled)
            is Borrowing.Refused -> Outcome.Failure(borrowing.failure)
        }
    }

    suspend fun evictIdle() {
        val stale = lock.withLock { removed { pooled -> isStale(pooled) } }
        stale.forEach { pooled -> discard(pooled) }
    }

    suspend fun close() {
        closed.store(true)
        val remaining = lock.withLock { removed { true } }
        remaining.forEach { pooled -> discard(pooled) }
    }

    private suspend fun verified(pooled: PooledSession): Outcome<Unit, ImapFailure> {
        val failure = checked(pooled)
        val isKept = failure == null && idleSessions == 0
        if (isKept) release(pooled)
        if (!isKept) discard(pooled)
        return failure?.let { found -> Outcome.Failure(found) } ?: Outcome.Success(Unit)
    }

    private suspend fun checked(pooled: PooledSession): ImapFailure? {
        var isAnswered = false
        try {
            val failure = pooled.session.check()
            isAnswered = true
            return failure
        } finally {
            if (!isAnswered) abandon(pooled)
        }
    }

    @Suppress("SuspendFunSwallowedCancellation")
    private suspend fun <T> runOn(pooled: PooledSession, action: ImapAction<T>): ActionOutcome<T> {
        val session = pooled.session
        session.begin()
        val outcome = try {
            action.perform(session)
        } catch (cancelled: CancellationException) {
            abandon(pooled)
            throw cancelled
        } catch (failure: IOException) {
            abandon(pooled)
            return ActionOutcome.Failed(Failures.ofOperation(failure, session.isMutationPending))
        }
        release(pooled.copy(releasedAt = timeSource.markNow()))
        return outcome
    }

    private suspend fun borrow(mailbox: ImapMailboxName?): Borrowing {
        var candidate = takeIdle(mailbox)
        while (candidate != null && !isUsable(candidate)) {
            discard(candidate)
            candidate = takeIdle(mailbox)
        }
        return candidate?.let(Borrowing::Ready) ?: opened()
    }

    private suspend fun takeIdle(mailbox: ImapMailboxName?): PooledSession? {
        val taken = lock.withLock {
            val preferred = idle.lastOrNull { pooled -> pooled.session.selection?.mailbox == mailbox }
            val chosen = preferred ?: idle.lastOrNull()
            chosen?.also { found -> idle.remove(found) }
        }
        taken ?: return null
        idleCount -= 1
        return taken
    }

    private suspend fun opened(): Borrowing = when (val opening = opener()) {
        is SessionOpening.Opened -> {
            listener.opened()
            val now = timeSource.markNow()
            Borrowing.Ready(PooledSession(session = opening.session, openedAt = now, releasedAt = now))
        }

        is SessionOpening.Failed -> {
            listener.failed(opening.failure)
            Borrowing.Refused(opening.failure)
        }
    }

    private suspend fun release(pooled: PooledSession) {
        if (!pooled.session.isUsable || closed.load()) {
            discard(pooled)
            return
        }
        lock.withLock { idle.addLast(pooled) }
        idleCount += 1
    }

    private fun removed(predicate: (PooledSession) -> Boolean): List<PooledSession> {
        val selected = idle.filter(predicate)
        idle.removeAll(selected)
        idleCount -= selected.size
        return selected
    }

    private suspend fun isUsable(pooled: PooledSession): Boolean =
        isFresh(pooled) && (pooled.releasedAt.elapsedNow() < settings.validateAfter || pooled.session.probe())

    private fun isFresh(pooled: PooledSession): Boolean = pooled.openedAt.elapsedNow() < settings.maxLifetime

    private fun isStale(pooled: PooledSession): Boolean =
        !isFresh(pooled) || pooled.releasedAt.elapsedNow() >= settings.idleTimeout

    private suspend fun discard(pooled: PooledSession) {
        pooled.session.logout()
        listener.closed()
    }

    private fun abandon(pooled: PooledSession) {
        pooled.session.close()
        listener.closed()
    }
}
