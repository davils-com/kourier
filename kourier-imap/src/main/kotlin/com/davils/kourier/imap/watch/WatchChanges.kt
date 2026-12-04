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

import com.davils.kourier.imap.fetch.FetchAttributes
import com.davils.kourier.imap.fetch.Flags
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.protocol.ImapClosedException
import com.davils.kourier.imap.protocol.response.ServerResponse
import com.davils.kourier.imap.protocol.response.isBye

internal object WatchChanges {
    private const val FETCH: String = "FETCH"
    private const val FLAGS: String = "FLAGS"
    private const val EXPUNGE: String = "EXPUNGE"
    private const val EXISTS: String = "EXISTS"

    fun of(responses: List<ServerResponse>, tracker: WatchTracker): WatchUpdate {
        if (responses.any { response -> response.isBye() }) throw ImapClosedException()
        val changes = mutableListOf<ImapChange>()
        val expunged = mutableListOf<ImapUid>()
        var exists: Long? = null
        responses.filterIsInstance<ServerResponse.Numbered>().forEach { response ->
            if (response.name == EXPUNGE) tracker.expunge(response.number)?.let(expunged::add)
            if (response.name == EXISTS) exists = response.number
            if (response.name == FETCH) flagsChange(response, tracker)?.let(changes::add)
        }
        val removed = listOfNotNull(expunged.takeIf { uids -> uids.isNotEmpty() }?.let(tracker::messagesOf))
        return WatchUpdate(removed.map(ImapChange::Expunged) + changes, exists)
    }

    private fun flagsChange(response: ServerResponse.Numbered, tracker: WatchTracker): ImapChange? {
        val flags = FetchAttributes.of(response.values)[FLAGS]
        val ref = tracker.refAt(response.number)
        if (flags == null || ref == null) return null
        return ImapChange.FlagsChanged(ref, Flags.of(flags))
    }
}
