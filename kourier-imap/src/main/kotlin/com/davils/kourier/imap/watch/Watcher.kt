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

import com.davils.kourier.imap.builder.ImapWatch
import com.davils.kourier.imap.fetch.FetchAttributes
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.IdleStart
import com.davils.kourier.imap.protocol.command.ImapArgument
import com.davils.kourier.imap.protocol.command.ImapCommand
import com.davils.kourier.imap.protocol.response.ServerResponse
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.number
import com.davils.kourier.imap.session.Failures
import com.davils.kourier.imap.session.ImapSession
import com.davils.kourier.imap.session.SelectOutcome
import com.davils.kourier.imap.session.SessionOpening
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import java.io.IOException
import kotlin.time.Duration

internal class Watcher(
    private val mailbox: ImapMailboxName,
    private val settings: ImapWatch,
    private val opener: suspend () -> SessionOpening,
    private val registry: WatchRegistry,
    private val listener: WatchListener,
) {
    fun changes(): Flow<ImapChange> = flow { watched(this) }

    private suspend fun watched(collector: FlowCollector<ImapChange>) {
        if (!registry.enter()) {
            collector.emit(ImapChange.Stopped(ImapFailure.TooManyWatches(settings.maxWatches)))
            return
        }
        listener.started(mailbox)
        try {
            looped(collector)
        } finally {
            registry.leave()
            listener.stopped(mailbox)
        }
    }

    private suspend fun looped(collector: FlowCollector<ImapChange>) {
        val tracker = WatchTracker()
        var backoff = settings.reconnectDelay
        while (registry.isOpen) {
            when (val ending = connected(collector, tracker)) {
                is WatchEnding.Stop -> return stopped(collector, ending)
                is WatchEnding.Retry -> backoff = retried(collector, ending, backoff)
            }
        }
    }

    private suspend fun stopped(collector: FlowCollector<ImapChange>, ending: WatchEnding.Stop) {
        val failure = ending.failure ?: return
        collector.emit(ImapChange.Stopped(failure))
    }

    private suspend fun retried(
        collector: FlowCollector<ImapChange>,
        retry: WatchEnding.Retry,
        backoff: Duration,
    ): Duration {
        listener.interrupted(mailbox, retry.failure)
        collector.emit(ImapChange.Interrupted(retry.failure))
        val wait = settings.reconnectDelay.takeIf { retry.hasConnected } ?: backoff
        delay(wait)
        return minOf(a = wait * 2, b = settings.maxReconnectDelay)
    }

    private suspend fun connected(collector: FlowCollector<ImapChange>, tracker: WatchTracker): WatchEnding {
        val session = when (val opening = opener()) {
            is SessionOpening.Opened -> opening.session
            is SessionOpening.Failed -> return endingOf(opening.failure, hasConnected = false)
        }
        return try {
            registry.guarded(session) { watching(collector, session, tracker) }
        } catch (failure: IOException) {
            interruptedBy(failure)
        } finally {
            session.close()
        }
    }

    private suspend fun watching(
        collector: FlowCollector<ImapChange>,
        session: ImapSession,
        tracker: WatchTracker,
    ): WatchEnding {
        val selection = when (val outcome = session.select(mailbox)) {
            is SelectOutcome.Selected -> outcome.selection
            is SelectOutcome.Refused -> return endingOf(outcome.failure, hasConnected = true)
        }
        val present = uidsOf(session.execute(ImapCommand.of(UID_SEARCH, ImapArgument.Atom(ALL))))
        tracker.reset(selection.uidValidity, present).forEach { change -> collector.emit(change) }
        while (registry.isOpen) {
            val responses = awaited(session)
            changesOf(session, responses, tracker).forEach { change -> collector.emit(change) }
        }
        return WatchEnding.Stop(null)
    }

    private suspend fun awaited(session: ImapSession): List<ServerResponse> {
        if (!session.capabilities.isIdleOffered) return polled(session)
        return when (val start = session.startIdle()) {
            is IdleStart.Refused -> polled(session)
            is IdleStart.Idling -> idled(session, start)
        }
    }

    private suspend fun idled(session: ImapSession, idling: IdleStart.Idling): List<ServerResponse> {
        if (idling.untagged.isNotEmpty()) return idling.untagged + session.stopIdle(idling).untagged
        val first = listOfNotNull(session.awaitIdle(settings.renewAfter))
        return first + session.stopIdle(idling).untagged
    }

    private suspend fun polled(session: ImapSession): List<ServerResponse> {
        delay(settings.pollInterval)
        return session.execute(ImapCommand(NOOP)).untagged
    }

    private suspend fun changesOf(
        session: ImapSession,
        responses: List<ServerResponse>,
        tracker: WatchTracker,
    ): List<ImapChange> {
        val update = WatchChanges.of(responses, tracker)
        val range = update.arrivalsAfter(tracker.size) ?: return update.changes
        return update.changes + listOfNotNull(tracker.arrive(arrivals(session, range)))
    }

    private fun interruptedBy(failure: IOException): WatchEnding {
        if (!registry.isOpen) return WatchEnding.Stop(null)
        return endingOf(Failures.during(failure), hasConnected = true)
    }

    private suspend fun arrivals(session: ImapSession, range: LongRange): List<ImapUid> {
        val items = ImapArgument.Items(listOf(ImapArgument.Atom(UID)))
        val result = session.execute(ImapCommand.of(FETCH, ImapArgument.Atom("${range.first}:${range.last}"), items))
        val uids = result.numbered(FETCH).mapNotNull { fetch -> FetchAttributes.of(fetch.values)[UID] }
        return uids.map { uid -> ImapUid(uid.number()) }
    }

    private fun uidsOf(result: CommandResult): List<ImapUid> {
        val numbers = result.data(SEARCH).flatMap { data -> data.values.map(ImapValue::number) }
        return numbers.sorted().map(::ImapUid)
    }

    private fun endingOf(failure: ImapFailure, hasConnected: Boolean): WatchEnding {
        if (!failure.isTransient) return WatchEnding.Stop(failure)
        return WatchEnding.Retry(failure, hasConnected)
    }

    private companion object {
        private const val UID_SEARCH: String = "UID SEARCH"
        private const val ALL: String = "ALL"
        private const val NOOP: String = "NOOP"
        private const val FETCH: String = "FETCH"
        private const val UID: String = "UID"
        private const val SEARCH: String = "SEARCH"
    }
}
