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

package com.davils.kourier.testing.imap.memory

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.imap.ImapMailbox
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.mailbox.ImapMailboxStatus
import com.davils.kourier.imap.message.ImapAppended
import com.davils.kourier.imap.message.ImapCopied
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapPart
import com.davils.kourier.imap.message.ImapRawMessage
import com.davils.kourier.imap.message.ImapSummary
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.search.ImapSearchBuilder
import com.davils.kourier.imap.search.searchOf
import com.davils.kourier.imap.watch.ImapChange
import kotlinx.coroutines.flow.Flow
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

internal class InMemoryMailbox(override val name: ImapMailboxName, private val engine: InMemoryEngine) :
    ImapMailbox {
    override suspend fun status(): ImapResult<ImapMailboxStatus> = engine.transact { context ->
        withFolder(context) { folder -> ActionOutcome.Done(statusOf(folder)) }
    }

    override suspend fun search(block: ImapSearchBuilder.() -> Unit): ImapResult<ImapMessageSet> {
        val criteria = searchOf(block)
        return engine.transact { context ->
            withFolder(context) { folder ->
                val matching = folder.messages.filter { message -> SearchMatcher.matches(criteria, message) }
                ActionOutcome.Done(folder.messagesOf(matching.map(InMemoryMessage::uid)))
            }
        }
    }

    override suspend fun summaries(set: ImapMessageSet): ImapResult<List<ImapSummary>> =
        read(set) { folder, messages -> messages.map { message -> summaryOf(folder, message) } }

    override suspend fun message(ref: ImapMessageRef): ImapResult<ImapMail?> =
        read(ImapMessageSet.of(ref)) { _, messages -> messages.firstOrNull()?.mail }

    override suspend fun raw(ref: ImapMessageRef): ImapResult<ImapRawMessage?> =
        read(ImapMessageSet.of(ref)) { _, messages ->
            messages.firstOrNull()?.let { message -> ImapRawMessage(ref, message.content) }
        }

    override suspend fun part(ref: ImapMessageRef, section: String): ImapResult<ImapPart?> =
        read(ImapMessageSet.of(ref)) { _, messages ->
            val parts = messages.flatMap { message -> InMemoryStructures.partsOf(message.mail) }
            parts.firstOrNull { part -> part.section == section }
        }

    override suspend fun addFlags(set: ImapMessageSet, flags: Set<ImapFlag>): ImapResult<Unit> =
        flagged(set) { current -> current + flags }

    override suspend fun removeFlags(set: ImapMessageSet, flags: Set<ImapFlag>): ImapResult<Unit> =
        flagged(set) { current -> current - flags }

    override suspend fun copy(set: ImapMessageSet, target: ImapMailboxName): ImapResult<ImapCopied> =
        engine.transact { context ->
            withMessages(context, set) { _, messages -> copied(context, messages, target) }
        }

    override suspend fun move(set: ImapMessageSet, target: ImapMailboxName): ImapResult<ImapCopied> =
        engine.transact { context ->
            withMessages(context, set) { folder, messages ->
                val copied = copied(context, messages, target)
                if (copied is ActionOutcome.Done) removed(context, folder, messages)
                copied
            }
        }

    override suspend fun delete(set: ImapMessageSet): ImapResult<Unit> = engine.transact { context ->
        withMessages(context, set) { folder, messages ->
            removed(context, folder, messages)
            ActionOutcome.Done(Unit)
        }
    }

    override suspend fun expunge(): ImapResult<Unit> = engine.transact { context ->
        withFolder(context) { folder ->
            removed(context, folder, folder.messages.filter { message -> ImapFlag.DELETED in message.flags })
            ActionOutcome.Done(Unit)
        }
    }

    override suspend fun append(
        content: ByteString,
        flags: Set<ImapFlag>,
        receivedAt: Instant?,
    ): ImapResult<ImapAppended> = engine.transact { context ->
        withFolder(context) { folder ->
            val message = InMemoryMessage(
                uid = folder.nextUid,
                content = content,
                flags = flags,
                internalDate = receivedAt ?: context.now,
                mail = context.parse(content),
            )
            context.store(name, folder.with(message))
            context.publish(name, ImapChange.Arrived(folder.messagesOf(listOf(message.uid))))
            ActionOutcome.Done(ImapAppended(ImapMessageRef(folder.validity, message.uid)))
        }
    }

    override fun watch(): Flow<ImapChange> = engine.changes(name)

    override fun toString(): String = "ImapMailbox($name)"

    private fun statusOf(folder: InMemoryFolder): ImapMailboxStatus {
        val unseen = folder.messages.count { message -> ImapFlag.SEEN !in message.flags }
        return ImapMailboxStatus(
            name = name,
            messages = folder.messages.size.toLong(),
            unseen = unseen.toLong(),
            uidNext = folder.nextUid,
            uidValidity = folder.validity,
        )
    }

    private fun summaryOf(folder: InMemoryFolder, message: InMemoryMessage): ImapSummary = ImapSummary(
        ref = ImapMessageRef(folder.validity, message.uid),
        flags = message.flags,
        size = message.content.size.toLong(),
        internalDate = message.internalDate,
        envelope = InMemoryStructures.envelopeOf(message.mail),
        structure = InMemoryStructures.structureOf(message.mail),
    )

    private fun copied(
        context: InMemoryEngine,
        messages: List<InMemoryMessage>,
        target: ImapMailboxName,
    ): ActionOutcome<ImapCopied> {
        val destination = context.folder(target) ?: return ActionOutcome.Failed(ImapFailure.MailboxNotFound(target))
        val first = destination.nextUid.value
        val copies = messages.mapIndexed { index, message -> message.copy(uid = ImapUid(first + index)) }
        val uids = copies.map(InMemoryMessage::uid)
        context.store(target, copies.fold(destination) { current, copy -> current.with(copy) })
        if (uids.isNotEmpty()) context.publish(target, ImapChange.Arrived(destination.messagesOf(uids)))
        return ActionOutcome.Done(ImapCopied(destination.messagesOf(uids)))
    }

    private fun removed(context: InMemoryEngine, folder: InMemoryFolder, messages: List<InMemoryMessage>) {
        if (messages.isEmpty()) return
        val uids = messages.map(InMemoryMessage::uid)
        context.update(name) { current -> current.without(uids.toSet()) }
        context.publish(name, ImapChange.Expunged(folder.messagesOf(uids)))
    }

    private suspend fun flagged(set: ImapMessageSet, change: (Set<ImapFlag>) -> Set<ImapFlag>): ImapResult<Unit> =
        engine.transact { context ->
            withMessages(context, set) { folder, messages ->
                val updated = messages.map { message -> message.copy(flags = change(message.flags)) }
                context.store(name, folder.replaced(updated))
                updated.forEach { message ->
                    val ref = ImapMessageRef(folder.validity, message.uid)
                    context.publish(name, ImapChange.FlagsChanged(ref, message.flags))
                }
                ActionOutcome.Done(Unit)
            }
        }

    private suspend fun <T> read(
        set: ImapMessageSet,
        block: (InMemoryFolder, List<InMemoryMessage>) -> T,
    ): ImapResult<T> = engine.transact { context ->
        withMessages(context, set) { folder, messages -> ActionOutcome.Done(block(folder, messages)) }
    }

    private fun <T> withMessages(
        context: InMemoryEngine,
        set: ImapMessageSet,
        block: (InMemoryFolder, List<InMemoryMessage>) -> ActionOutcome<T>,
    ): ActionOutcome<T> = withFolder(context) { folder -> checked(folder, set, block) }

    private fun <T> checked(
        folder: InMemoryFolder,
        set: ImapMessageSet,
        block: (InMemoryFolder, List<InMemoryMessage>) -> ActionOutcome<T>,
    ): ActionOutcome<T> {
        if (folder.validity != set.uidValidity) {
            return ActionOutcome.Failed(
                ImapFailure.UidValidityChanged(expected = set.uidValidity, actual = folder.validity),
            )
        }
        return block(folder, folder.selected(set))
    }

    private fun <T> withFolder(context: InMemoryEngine, block: (InMemoryFolder) -> ActionOutcome<T>): ActionOutcome<T> {
        val folder = context.folder(name) ?: return ActionOutcome.Failed(ImapFailure.MailboxNotFound(name))
        return block(folder)
    }
}
