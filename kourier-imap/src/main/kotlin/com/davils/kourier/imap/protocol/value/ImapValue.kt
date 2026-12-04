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

internal sealed interface ImapValue {
    data class Atom(val text: String) : ImapValue

    data class Number(val value: Long) : ImapValue

    class Text(val bytes: ByteArray) : ImapValue {
        val string: String get() = bytes.decodeToString()

        override fun toString(): String = "Text($string)"
    }

    data object Nil : ImapValue

    data class Items(val values: List<ImapValue>) : ImapValue
}
