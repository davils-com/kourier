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

import kotlin.io.encoding.Base64

internal object ModifiedUtf7 {
    private const val SHIFT: Char = '&'
    private const val UNSHIFT: Char = '-'
    private const val ESCAPED_SHIFT: String = "&-"
    private val PRINTABLE: CharRange = ' '..'~'
    private val base64: Base64 = Base64.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    fun encode(text: String): String {
        val encoded = StringBuilder()
        val pending = StringBuilder()
        text.forEach { character ->
            if (character !in PRINTABLE) pending.append(character)
            if (character in PRINTABLE) {
                flush(pending, encoded)
                encoded.append(ESCAPED_SHIFT.takeIf { character == SHIFT } ?: character.toString())
            }
        }
        flush(pending, encoded)
        return encoded.toString()
    }

    fun decode(text: String): String {
        val decoded = StringBuilder()
        var index = 0
        while (index < text.length) {
            val end = shiftedEnd(text, index)
            if (end < 0) decoded.append(text[index])
            if (end >= 0) decoded.append(segment(text.substring(startIndex = index + 1, endIndex = end)))
            index = maxOf(a = index, b = end) + 1
        }
        return decoded.toString()
    }

    private fun shiftedEnd(text: String, index: Int): Int {
        if (text[index] != SHIFT) return -1
        return text.indexOf(UNSHIFT, index)
    }

    private fun segment(encoded: String): String {
        if (encoded.isEmpty()) return SHIFT.toString()
        val bytes = runCatching { base64.decode(encoded.replace(oldChar = ',', newChar = '/')) }.getOrNull()
        return bytes?.toString(Charsets.UTF_16BE) ?: "$SHIFT$encoded$UNSHIFT"
    }

    private fun flush(pending: StringBuilder, encoded: StringBuilder) {
        if (pending.isEmpty()) return
        val bytes = pending.toString().toByteArray(Charsets.UTF_16BE)
        val shifted = base64.encode(bytes).replace(oldChar = '/', newChar = ',')
        encoded.append("$SHIFT$shifted$UNSHIFT")
        pending.clear()
    }
}
