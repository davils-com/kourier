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
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.builder.ImapLimitsBuilder
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.mime.parser.MimeLimits
import com.davils.kourier.imap.mime.parser.MimeParser
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.watch.ImapChange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.bytestring.ByteString
import kotlin.time.Clock
import kotlin.time.Instant

internal class InMemoryEngine(mailboxes: Set<ImapMailboxName>, private val clock: Clock) {
    private val lock = Mutex()

    private val parser = MimeParser(
        MimeLimits(
            maxParts = ImapLimitsBuilder.DEFAULT_MAX_PARTS,
            maxDepth = ImapLimitsBuilder.DEFAULT_MAX_DEPTH,
        ),
    )

    private val events = MutableSharedFlow<Pair<ImapMailboxName, ImapChange>>(extraBufferCapacity = CAPACITY)

    private var validity = 0L

    private var folders: Map<ImapMailboxName, InMemoryFolder> = mailboxes.associateWith { _ -> emptyFolder() }

    val state: MutableStateFlow<MailClientState> = MutableStateFlow(MailClientState.Open)

    val now: Instant get() = clock.now()

    val names: List<ImapMailboxName> get() = folders.keys.sortedBy(ImapMailboxName::value)

    suspend fun <T> transact(block: (InMemoryEngine) -> ActionOutcome<T>): ImapResult<T> {
        if (state.value != MailClientState.Open) return ImapResult.Closed
        return when (val outcome = lock.withLock { block(this) }) {
            is ActionOutcome.Done -> ImapResult.Success(outcome.value, attempts = 1)
            is ActionOutcome.Failed -> ImapResult.Rejected(outcome.failure, attempts = 1)
        }
    }

    fun folder(name: ImapMailboxName): InMemoryFolder? = folders[name]

    fun store(name: ImapMailboxName, folder: InMemoryFolder) {
        folders = folders + (name to folder)
    }

    fun update(name: ImapMailboxName, transform: (InMemoryFolder) -> InMemoryFolder) {
        store(name, transform(folders.getValue(name)))
    }

    fun remove(name: ImapMailboxName) {
        folders = folders - name
    }

    fun emptyFolder(): InMemoryFolder {
        validity += 1
        return InMemoryFolder.empty(ImapUidValidity(validity))
    }

    fun publish(name: ImapMailboxName, change: ImapChange) {
        events.tryEmit(name to change)
    }

    fun parse(content: ByteString): ImapMail = parser.parse(content.toByteArray())

    fun changes(name: ImapMailboxName): Flow<ImapChange> =
        events.filter { (mailbox, _) -> mailbox == name }.map { (_, change) -> change }

    private companion object {
        private const val CAPACITY: Int = 1024
    }
}
