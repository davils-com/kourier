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

package com.davils.kourier.imap.action

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.imap.ImapOperation
import com.davils.kourier.imap.action.response.CodeResponses
import com.davils.kourier.imap.codec.ImapDates
import com.davils.kourier.imap.codec.UidSets
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapAppended
import com.davils.kourier.imap.message.ImapCopied
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.Capabilities
import com.davils.kourier.imap.protocol.command.ImapArgument
import com.davils.kourier.imap.protocol.command.ImapCommand
import com.davils.kourier.imap.session.ImapSession
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

internal object WriteActions {
    private const val UID_STORE: String = "UID STORE"
    private const val UID_COPY: String = "UID COPY"
    private const val UID_MOVE: String = "UID MOVE"
    private const val UID_EXPUNGE: String = "UID EXPUNGE"
    private const val EXPUNGE: String = "EXPUNGE"
    private const val APPEND: String = "APPEND"
    private const val ADD: String = "+FLAGS.SILENT"
    private const val REMOVE: String = "-FLAGS.SILENT"

    fun addFlags(mailbox: ImapMailboxName, set: ImapMessageSet, flags: Set<ImapFlag>): ImapAction<Unit> =
        ImapAction(ImapOperation.AddFlags, mailbox) { session ->
            session.within(mailbox, set.uidValidity) { _ -> stored(session, set, FlagChange(ADD, flags)) }
        }

    fun removeFlags(mailbox: ImapMailboxName, set: ImapMessageSet, flags: Set<ImapFlag>): ImapAction<Unit> =
        ImapAction(ImapOperation.RemoveFlags, mailbox) { session ->
            session.within(mailbox, set.uidValidity) { _ -> stored(session, set, FlagChange(REMOVE, flags)) }
        }

    fun copy(mailbox: ImapMailboxName, set: ImapMessageSet, target: ImapMailboxName): ImapAction<ImapCopied> =
        ImapAction(ImapOperation.Copy, mailbox) { session ->
            session.within(
                mailbox,
                set.uidValidity,
            ) { _ -> transferred(session = session, name = UID_COPY, set = set, target = target) }
        }

    fun move(mailbox: ImapMailboxName, set: ImapMessageSet, target: ImapMailboxName): ImapAction<ImapCopied> =
        ImapAction(ImapOperation.Move, mailbox) { session ->
            session.within(mailbox, set.uidValidity) { _ -> moved(session, set, target) }
        }

    fun delete(mailbox: ImapMailboxName, set: ImapMessageSet): ImapAction<Unit> =
        ImapAction(ImapOperation.DeleteMessages, mailbox) { session ->
            session.within(mailbox, set.uidValidity) { _ -> removed(session, set) }
        }

    fun expunge(mailbox: ImapMailboxName): ImapAction<Unit> = ImapAction(
        ImapOperation.Expunge,
        mailbox,
    ) { session ->
        session.within(mailbox, expected = null) { _ ->
            session.completed(ImapCommand(EXPUNGE), mailbox, isMutation = true) { }
        }
    }

    fun append(
        mailbox: ImapMailboxName,
        content: ByteString,
        flags: Set<ImapFlag>,
        receivedAt: Instant?,
    ): ImapAction<ImapAppended> = ImapAction(ImapOperation.Append, mailbox) { session ->
        appended(session, mailbox, AppendRequest(content, flags, receivedAt))
    }

    private suspend fun stored(session: ImapSession, set: ImapMessageSet, change: FlagChange): ActionOutcome<Unit> {
        if (set.isEmpty || change.flags.isEmpty()) return ActionOutcome.Done(Unit)
        val flags = ImapArgument.Items(change.flags.map { flag -> ImapArgument.Atom(flag.value) })
        val command = ImapCommand(UID_STORE, listOf(uidsOf(set), ImapArgument.Atom(change.keyword), flags))
        return session.completed(command, mailbox = null) { }
    }

    private suspend fun moved(
        session: ImapSession,
        set: ImapMessageSet,
        target: ImapMailboxName,
    ): ActionOutcome<ImapCopied> {
        if (session.capabilities.isMoveOffered) {
            return transferred(
                session = session,
                name = UID_MOVE,
                set = set,
                target = target,
            )
        }
        return emulatedMove(session, set, target)
    }

    private suspend fun emulatedMove(
        session: ImapSession,
        set: ImapMessageSet,
        target: ImapMailboxName,
    ): ActionOutcome<ImapCopied> {
        if (!session.capabilities.isUidPlusOffered) {
            return ActionOutcome.Failed(ImapFailure.ExtensionUnavailable(Capabilities.MOVE))
        }
        val copied = transferred(session = session, name = UID_COPY, set = set, target = target)
        return copied.then { value -> removed(session, set).then { _ -> ActionOutcome.Done(value) } }
    }

    private suspend fun removed(session: ImapSession, set: ImapMessageSet): ActionOutcome<Unit> {
        if (!session.capabilities.isUidPlusOffered) {
            return ActionOutcome.Failed(ImapFailure.ExtensionUnavailable(Capabilities.UIDPLUS))
        }
        val stored = stored(session, set, FlagChange(ADD, setOf(ImapFlag.DELETED)))
        return stored.then { _ -> expunged(session, set) }
    }

    private suspend fun expunged(session: ImapSession, set: ImapMessageSet): ActionOutcome<Unit> {
        if (set.isEmpty) return ActionOutcome.Done(Unit)
        return session.completed(ImapCommand.of(UID_EXPUNGE, uidsOf(set)), mailbox = null, isMutation = true) { }
    }

    private suspend fun transferred(
        session: ImapSession,
        name: String,
        set: ImapMessageSet,
        target: ImapMailboxName,
    ): ActionOutcome<ImapCopied> {
        if (set.isEmpty) return ActionOutcome.Done(ImapCopied(null))
        val command = ImapCommand.of(name, uidsOf(set), ImapSession.nameOf(target))
        return session.completed(
            command,
            target,
            isMutation = true,
        ) { result -> ImapCopied(CodeResponses.copiedOf(result)) }
    }

    private suspend fun appended(
        session: ImapSession,
        mailbox: ImapMailboxName,
        request: AppendRequest,
    ): ActionOutcome<ImapAppended> {
        val limit = session.capabilities.appendLimit
        val size = request.content.size.toLong()
        if (limit != null && size > limit) return ActionOutcome.Failed(ImapFailure.MessageTooLarge(size, limit))
        val arguments = listOfNotNull(
            ImapSession.nameOf(mailbox),
            ImapArgument.Items(request.flags.map { flag -> ImapArgument.Atom(flag.value) }),
            request.receivedAt?.let { instant -> ImapArgument.Text(ImapDates.format(instant)) },
            ImapArgument.Literal(request.content),
        )
        return session.completed(ImapCommand(APPEND, arguments), mailbox, isMutation = true) { result ->
            ImapAppended(CodeResponses.appendedOf(result))
        }
    }

    private fun uidsOf(set: ImapMessageSet): ImapArgument = ImapArgument.Atom(UidSets.of(set.uids))
}
