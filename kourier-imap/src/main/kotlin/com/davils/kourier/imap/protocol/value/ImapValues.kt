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

package com.davils.kourier.imap.protocol.value

import com.davils.kourier.imap.protocol.ImapProtocolException

internal fun ImapValue.textOrNull(): String? = when (this) {
    is ImapValue.Atom -> text
    is ImapValue.Number -> value.toString()
    is ImapValue.Text -> string
    is ImapValue.Nil -> null
    is ImapValue.Items -> throw ImapProtocolException("The server sent a list where it expected a string")
}

internal fun ImapValue.bytesOrNull(): ByteArray? = when (this) {
    is ImapValue.Text -> bytes
    is ImapValue.Nil -> null
    is ImapValue.Atom, is ImapValue.Number, is ImapValue.Items -> textOrNull()?.encodeToByteArray()
}

internal fun ImapValue.number(): Long = (this as? ImapValue.Number)?.value ?: throw ImapProtocolException(
    "The server sent $this where it expected a number",
)

internal fun ImapValue.items(): List<ImapValue> = when (this) {
    is ImapValue.Items -> {
        values
    }

    is ImapValue.Nil -> {
        emptyList()
    }

    is ImapValue.Atom, is ImapValue.Number, is ImapValue.Text -> {
        throw ImapProtocolException("The server sent $this where it expected a list")
    }
}

internal fun List<ImapValue>.valueAt(index: Int): ImapValue =
    getOrNull(index) ?: throw ImapProtocolException("The server sent a list with fewer than ${index + 1} entries")
