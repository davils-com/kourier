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

import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity

internal class WatchTracker {
    private var validity: ImapUidValidity = ImapUidValidity(0L)

    private var hasSnapshot: Boolean = false

    private val uids = mutableListOf<ImapUid>()

    val size: Int get() = uids.size

    fun reset(current: ImapUidValidity, present: List<ImapUid>): List<ImapChange> {
        val previous = validity
        val known = uids.toList()
        val isFirst = !hasSnapshot
        validity = current
        hasSnapshot = true
        uids.clear()
        uids += present
        if (isFirst) return emptyList()
        return differences(previous = previous, current = current, known = known, present = present)
    }

    private fun differences(
        previous: ImapUidValidity,
        current: ImapUidValidity,
        known: List<ImapUid>,
        present: List<ImapUid>,
    ): List<ImapChange> {
        if (previous != current) return listOf(ImapChange.Invalidated(current))
        val expunged = known - present.toSet()
        val arrived = present - known.toSet()
        return listOfNotNull(
            expunged.takeIf { found -> found.isNotEmpty() }?.let { found ->
                ImapChange.Expunged(
                    messagesOf(found),
                )
            },
            arrived.takeIf { found -> found.isNotEmpty() }?.let { found -> ImapChange.Arrived(messagesOf(found)) },
        )
    }

    fun expunge(sequence: Long): ImapUid? {
        val index = (sequence - 1).toInt().takeIf { candidate -> candidate in uids.indices } ?: return null
        return uids.removeAt(index)
    }

    fun refAt(sequence: Long): ImapMessageRef? {
        val uid = uids.getOrNull((sequence - 1).toInt()) ?: return null
        return ImapMessageRef(validity, uid)
    }

    fun arrive(arrived: List<ImapUid>): ImapChange? {
        val known = uids.toSet()
        val fresh = arrived.filterNot { uid -> uid in known }
        uids += fresh
        return fresh.takeIf { found -> found.isNotEmpty() }?.let { found -> ImapChange.Arrived(messagesOf(found)) }
    }

    fun messagesOf(found: List<ImapUid>): ImapMessageSet = ImapMessageSet(validity, found)
}
