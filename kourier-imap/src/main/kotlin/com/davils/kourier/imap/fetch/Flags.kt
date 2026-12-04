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

package com.davils.kourier.imap.fetch

import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.items
import com.davils.kourier.imap.protocol.value.textOrNull

internal object Flags {
    private const val RECENT: String = "\\Recent"

    fun of(value: ImapValue?): Set<ImapFlag> {
        val items = value?.items().orEmpty()
        val names = items.mapNotNull(ImapValue::textOrNull)
        val kept = names.filterNot { name -> name.equals(RECENT, ignoreCase = true) }
        return kept.mapTo(mutableSetOf(), ::ImapFlag)
    }
}
