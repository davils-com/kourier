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
import com.davils.kourier.imap.action.response.FetchResponses
import com.davils.kourier.imap.codec.UidSets
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapPart
import com.davils.kourier.imap.message.ImapRawMessage
import com.davils.kourier.imap.message.ImapSummary
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.protocol.command.ImapArgument
import com.davils.kourier.imap.protocol.command.ImapCommand
import com.davils.kourier.imap.search.ImapSearch
import com.davils.kourier.imap.search.SearchEncoding
import com.davils.kourier.imap.session.ImapSession

internal class ReadActions(private val responses: FetchResponses) {
    fun search(mailbox: ImapMailboxName, criteria: ImapSearch): ImapAction<ImapMessageSet> =
        ImapAction(ImapOperation.Search, mailbox) { session ->
            session.within(mailbox, expected = null) { selection ->
                val command = ImapCommand(UID_SEARCH, SearchEncoding.encode(criteria))
                session.completed(command, mailbox) { result -> responses.searched(result, selection.uidValidity) }
            }
        }

    fun summaries(mailbox: ImapMailboxName, set: ImapMessageSet): ImapAction<List<ImapSummary>> =
        ImapAction(ImapOperation.Summaries, mailbox) { session ->
            session.within(mailbox, set.uidValidity) { _ -> summariesOf(session, mailbox, set) }
        }

    fun raw(mailbox: ImapMailboxName, ref: ImapMessageRef): ImapAction<ImapRawMessage?> =
        ImapAction(ImapOperation.Raw, mailbox) { session -> rawOf(session, mailbox, ref) }

    fun message(mailbox: ImapMailboxName, ref: ImapMessageRef): ImapAction<ImapMail?> =
        ImapAction(ImapOperation.Message, mailbox) { session ->
            rawOf(session, mailbox, ref).then { raw -> responses.mail(raw) }
        }

    fun part(mailbox: ImapMailboxName, ref: ImapMessageRef, section: String): ImapAction<ImapPart?> =
        ImapAction(ImapOperation.Part, mailbox) { session ->
            session.within(mailbox, ref.uidValidity) { _ ->
                val items = listOf(UID, BODYSTRUCTURE, "BODY.PEEK[$section]")
                session.completed(fetch(ref.uid.toString(), items), mailbox) { result ->
                    responses.part(result, ref.uid, section)
                }
            }
        }

    private suspend fun rawOf(
        session: ImapSession,
        mailbox: ImapMailboxName,
        ref: ImapMessageRef,
    ): ActionOutcome<ImapRawMessage?> = session.within(mailbox, ref.uidValidity) { _ ->
        session.completed(
            fetch(ref.uid.toString(), listOf(UID, BODY_PEEK)),
            mailbox,
        ) { result -> responses.raw(result, ref) }
    }

    private suspend fun summariesOf(
        session: ImapSession,
        mailbox: ImapMailboxName,
        set: ImapMessageSet,
    ): ActionOutcome<List<ImapSummary>> {
        if (set.isEmpty) return ActionOutcome.Done(emptyList())
        return session.completed(fetch(UidSets.of(set.uids), SUMMARY_ITEMS), mailbox) { result ->
            responses.summaries(result, set)
        }
    }

    private fun fetch(set: String, items: List<String>): ImapCommand =
        ImapCommand.of(UID_FETCH, ImapArgument.Atom(set), ImapArgument.Items(items.map(ImapArgument::Atom)))

    private companion object {
        private const val UID_SEARCH: String = "UID SEARCH"
        private const val UID_FETCH: String = "UID FETCH"
        private const val UID: String = "UID"
        private const val BODYSTRUCTURE: String = "BODYSTRUCTURE"
        private const val BODY_PEEK: String = "BODY.PEEK[]"
        private val SUMMARY_ITEMS: List<String> =
            listOf(UID, "FLAGS", "INTERNALDATE", "RFC822.SIZE", "ENVELOPE", BODYSTRUCTURE)
    }
}
