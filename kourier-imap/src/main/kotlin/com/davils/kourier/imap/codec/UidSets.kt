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

package com.davils.kourier.imap.codec

import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.protocol.ImapProtocolException

internal object UidSets {
    fun of(uids: Collection<ImapUid>): String {
        val sorted = uids.mapTo(sortedSetOf(), ImapUid::value)
        val ranges = sorted.fold(emptyList<LongRange>(), ::extended)
        return ranges.joinToString(separator = ",", transform = ::rangeOf)
    }

    fun parse(text: String): List<ImapUid> = text.split(',').flatMap { part ->
        val bounds = part.split(':').mapNotNull(String::toLongOrNull)
        if (bounds.isEmpty()) throw ImapProtocolException("The server sent the malformed uid set '$text'")
        (bounds.min()..bounds.max()).map(::ImapUid)
    }

    private fun rangeOf(range: LongRange): String {
        val bounds = listOf(range.first, range.last)
        return bounds.distinct().joinToString(separator = ":")
    }

    private fun extended(ranges: List<LongRange>, uid: Long): List<LongRange> {
        val last = ranges.lastOrNull()
        if (last == null || last.last + 1 != uid) return ranges + listOf(uid..uid)
        return ranges.dropLast(1) + listOf(last.first..uid)
    }
}
