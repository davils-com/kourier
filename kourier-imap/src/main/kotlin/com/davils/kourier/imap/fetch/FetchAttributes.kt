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

import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.items
import com.davils.kourier.imap.protocol.value.textOrNull

internal class FetchAttributes(private val values: Map<String, ImapValue>) {
    operator fun get(name: String): ImapValue? = values[name]

    fun required(name: String): ImapValue = values[name] ?: throw ImapProtocolException("The server sent no $name")

    companion object {
        private const val PEEK: String = ".PEEK"

        fun of(values: List<ImapValue>): FetchAttributes {
            val first = values.firstOrNull()
            val items = first?.items().orEmpty()
            val pairs = items.chunked(2)
            val named = pairs.filter { pair -> pair.size == 2 }
            return FetchAttributes(named.associate { (key, value) -> keyOf(key) to value })
        }

        private fun keyOf(key: ImapValue): String {
            val text = key.textOrNull() ?: throw ImapProtocolException("The server sent a fetch item without a name")
            return text.uppercase().replace(oldValue = PEEK, newValue = "")
        }
    }
}
