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
import com.davils.kourier.imap.action.response.MailboxResponses
import com.davils.kourier.imap.mailbox.ImapMailboxInfo
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.mailbox.ImapMailboxStatus
import com.davils.kourier.imap.protocol.command.ImapArgument
import com.davils.kourier.imap.protocol.command.ImapCommand
import com.davils.kourier.imap.protocol.value.items
import com.davils.kourier.imap.session.ImapSession

internal object MailboxActions {
    private const val LIST: String = "LIST"
    private const val STATUS: String = "STATUS"
    private const val CREATE: String = "CREATE"
    private const val DELETE: String = "DELETE"
    private const val RENAME: String = "RENAME"
    private const val ALL: String = "*"
    private const val MESSAGES: String = "MESSAGES"
    private const val UNSEEN: String = "UNSEEN"
    private const val UID_NEXT: String = "UIDNEXT"
    private const val UID_VALIDITY: String = "UIDVALIDITY"
    private val STATUS_ITEMS: List<String> = listOf(MESSAGES, UNSEEN, UID_NEXT, UID_VALIDITY)

    fun list(): ImapAction<List<ImapMailboxInfo>> = ImapAction(
        ImapOperation.Mailboxes,
        mailbox = null,
    ) { session ->
        val command = ImapCommand.of(LIST, ImapArgument.Text(""), ImapArgument.Text(ALL))
        session.completed(command, mailbox = null) { result -> result.data(LIST).map(MailboxResponses::infoOf) }
    }

    fun create(name: ImapMailboxName): ImapAction<Unit> = ImapAction(ImapOperation.Create, name) { session ->
        session.completed(ImapCommand.of(CREATE, ImapSession.nameOf(name)), name, isMutation = true) { }
    }

    fun delete(name: ImapMailboxName): ImapAction<Unit> = ImapAction(ImapOperation.Delete, name) { session ->
        session.release(name)
        session.completed(ImapCommand.of(DELETE, ImapSession.nameOf(name)), name, isMutation = true) { }
    }

    fun rename(from: ImapMailboxName, to: ImapMailboxName): ImapAction<Unit> =
        ImapAction(ImapOperation.Rename, from) { session ->
            session.release(from)
            val command = ImapCommand.of(RENAME, ImapSession.nameOf(from), ImapSession.nameOf(to))
            session.completed(command, from, isMutation = true) { }
        }

    fun status(name: ImapMailboxName): ImapAction<ImapMailboxStatus> =
        ImapAction(ImapOperation.Status, name) { session ->
            val items = ImapArgument.Items(STATUS_ITEMS.map(ImapArgument::Atom))
            session.completed(ImapCommand.of(STATUS, ImapSession.nameOf(name), items), name) { result ->
                MailboxResponses.statusOf(name, result)
            }
        }
}
