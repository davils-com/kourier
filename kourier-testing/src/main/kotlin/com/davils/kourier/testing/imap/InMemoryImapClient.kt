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

package com.davils.kourier.testing.imap

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.ReasonCode
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.imap.ImapClient
import com.davils.kourier.imap.ImapMailbox
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.mailbox.ImapMailboxInfo
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.testing.imap.memory.InMemoryEngine
import com.davils.kourier.testing.imap.memory.InMemoryFolder
import com.davils.kourier.testing.imap.memory.InMemoryMailbox
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock
import kotlin.time.Duration

/**
 * An IMAP client that keeps its mailboxes in memory, for tests of code that reads mail. It behaves like a server that
 * offers every extension and never fails on its own.
 *
 * @param mailboxes the mailboxes to start with.
 * @param clock the clock of dates.
 * @property name the name of the client; `in-memory` by default.
 * @since 1.0.0
 */
public class InMemoryImapClient(
    mailboxes: Set<ImapMailboxName> = setOf(ImapMailboxName.INBOX),
    clock: Clock = Clock.System,
    override val name: String = "in-memory",
) : ImapClient {
    private val engine = InMemoryEngine(mailboxes, clock)

    override val state: StateFlow<MailClientState> = engine.state.asStateFlow()

    override suspend fun mailboxes(): ImapResult<List<ImapMailboxInfo>> = engine.transact { context ->
        ActionOutcome.Done(context.names.map(::infoOf))
    }

    override suspend fun create(mailbox: ImapMailboxName): ImapResult<Unit> =
        engine.transact { context -> created(context, mailbox) }

    override suspend fun delete(mailbox: ImapMailboxName): ImapResult<Unit> =
        engine.transact { context -> deleted(context, mailbox) }

    override suspend fun rename(from: ImapMailboxName, to: ImapMailboxName): ImapResult<Unit> =
        engine.transact { context -> renamed(context, from, to) }

    override fun mailbox(name: ImapMailboxName): ImapMailbox = InMemoryMailbox(name, engine)

    override suspend fun connect(): Outcome<Unit, ImapFailure> {
        val isOpen = engine.state.value == MailClientState.Open
        return Outcome.Success(Unit).takeIf { isOpen } ?: Outcome.Failure(ImapFailure.ConnectionFailed(NOT_OPEN))
    }

    override suspend fun drain(timeout: Duration): Boolean {
        engine.state.compareAndSet(expect = MailClientState.Open, update = MailClientState.Draining)
        return true
    }

    override suspend fun close() {
        engine.state.value = MailClientState.Closed
    }

    override suspend fun check(): Health = when (engine.state.value) {
        MailClientState.Open -> Health.Up
        MailClientState.Draining -> Health.degraded(ReasonCode.StateMatched)
        MailClientState.Closed -> Health.down(ReasonCode.StateMatched)
    }

    private fun created(context: InMemoryEngine, mailbox: ImapMailboxName): ActionOutcome<Unit> {
        if (context.folder(mailbox) != null) return ActionOutcome.Failed(ImapFailure.MailboxExists(mailbox))
        context.store(mailbox, context.emptyFolder())
        return ActionOutcome.Done(Unit)
    }

    private fun deleted(context: InMemoryEngine, mailbox: ImapMailboxName): ActionOutcome<Unit> {
        if (context.folder(mailbox) == null) return ActionOutcome.Failed(ImapFailure.MailboxNotFound(mailbox))
        context.remove(mailbox)
        return ActionOutcome.Done(Unit)
    }

    private fun renamed(context: InMemoryEngine, from: ImapMailboxName, to: ImapMailboxName): ActionOutcome<Unit> {
        val folder = context.folder(from) ?: return ActionOutcome.Failed(ImapFailure.MailboxNotFound(from))
        return movedTo(context = context, folder = folder, from = from, to = to)
    }

    private fun movedTo(
        context: InMemoryEngine,
        folder: InMemoryFolder,
        from: ImapMailboxName,
        to: ImapMailboxName,
    ): ActionOutcome<Unit> {
        if (context.folder(to) != null) return ActionOutcome.Failed(ImapFailure.MailboxExists(to))
        context.remove(from)
        context.store(to, folder)
        return ActionOutcome.Done(Unit)
    }

    private fun infoOf(name: ImapMailboxName): ImapMailboxInfo = ImapMailboxInfo(
        name = name,
        delimiter = DELIMITER,
        specialUse = null,
        isSelectable = true,
        hasChildren = null,
    )

    private companion object {
        private const val DELIMITER: Char = '/'
        private const val NOT_OPEN: String = "the client is draining or closed"
    }
}
