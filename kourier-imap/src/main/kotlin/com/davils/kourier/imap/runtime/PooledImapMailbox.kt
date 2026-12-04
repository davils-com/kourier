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

package com.davils.kourier.imap.runtime

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.imap.ImapMailbox
import com.davils.kourier.imap.action.MailboxActions
import com.davils.kourier.imap.action.ReadActions
import com.davils.kourier.imap.action.WriteActions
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
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.search.ImapSearchBuilder
import com.davils.kourier.imap.search.searchOf
import com.davils.kourier.imap.watch.ImapChange
import kotlinx.coroutines.flow.Flow
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

internal class PooledImapMailbox(
    override val name: ImapMailboxName,
    private val client: PooledImapClient,
    private val reads: ReadActions,
) : ImapMailbox {
    override suspend fun status(): ImapResult<ImapMailboxStatus> = client.run(MailboxActions.status(name))

    override suspend fun search(block: ImapSearchBuilder.() -> Unit): ImapResult<ImapMessageSet> =
        client.run(reads.search(name, searchOf(block)))

    override suspend fun summaries(set: ImapMessageSet): ImapResult<List<ImapSummary>> =
        client.run(reads.summaries(name, set))

    override suspend fun message(ref: ImapMessageRef): ImapResult<ImapMail?> = client.run(reads.message(name, ref))

    override suspend fun raw(ref: ImapMessageRef): ImapResult<ImapRawMessage?> = client.run(reads.raw(name, ref))

    override suspend fun part(ref: ImapMessageRef, section: String): ImapResult<ImapPart?> =
        client.run(reads.part(name, ref, section))

    override suspend fun addFlags(set: ImapMessageSet, flags: Set<ImapFlag>): ImapResult<Unit> =
        client.run(WriteActions.addFlags(name, set, flags))

    override suspend fun removeFlags(set: ImapMessageSet, flags: Set<ImapFlag>): ImapResult<Unit> =
        client.run(WriteActions.removeFlags(name, set, flags))

    override suspend fun copy(set: ImapMessageSet, target: ImapMailboxName): ImapResult<ImapCopied> =
        client.run(WriteActions.copy(name, set, target))

    override suspend fun move(set: ImapMessageSet, target: ImapMailboxName): ImapResult<ImapCopied> =
        client.run(WriteActions.move(name, set, target))

    override suspend fun delete(set: ImapMessageSet): ImapResult<Unit> = client.run(
        WriteActions.delete(name, set),
    )

    override suspend fun expunge(): ImapResult<Unit> = client.run(WriteActions.expunge(name))

    override suspend fun append(
        content: ByteString,
        flags: Set<ImapFlag>,
        receivedAt: Instant?,
    ): ImapResult<ImapAppended> = client.run(
        WriteActions.append(mailbox = name, content = content, flags = flags, receivedAt = receivedAt),
    )

    override fun watch(): Flow<ImapChange> = client.watcher(name).changes()

    override fun toString(): String = "ImapMailbox($name)"
}
