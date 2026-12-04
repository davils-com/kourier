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

package com.davils.kourier.testing.imap.memory

import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity

internal class InMemoryFolder(
    val validity: ImapUidValidity,
    val nextUid: ImapUid,
    val messages: List<InMemoryMessage>,
) {
    fun with(message: InMemoryMessage): InMemoryFolder =
        InMemoryFolder(validity, ImapUid(message.uid.value + 1), messages + message)

    fun selected(set: ImapMessageSet): List<InMemoryMessage> {
        val uids = set.uids.toSet()
        return messages.filter { message -> message.uid in uids }
    }

    fun without(uids: Set<ImapUid>): InMemoryFolder =
        InMemoryFolder(validity, nextUid, messages.filterNot { message -> message.uid in uids })

    fun replaced(changed: List<InMemoryMessage>): InMemoryFolder {
        val byUid = changed.associateBy(InMemoryMessage::uid)
        return InMemoryFolder(validity, nextUid, messages.map { message -> byUid[message.uid] ?: message })
    }

    fun messagesOf(uids: List<ImapUid>): ImapMessageSet = ImapMessageSet(validity, uids)

    companion object {
        fun empty(validity: ImapUidValidity): InMemoryFolder = InMemoryFolder(validity, ImapUid(1), emptyList())
    }
}
