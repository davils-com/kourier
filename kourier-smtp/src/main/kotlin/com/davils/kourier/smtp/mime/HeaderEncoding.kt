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

package com.davils.kourier.smtp.mime

import kotlin.io.encoding.Base64

internal object HeaderEncoding {
    private const val FIRST_PRINTABLE: Char = ' '
    private const val LAST_PRINTABLE: Char = '~'
    private const val MAX_WORD_BYTES: Int = 45
    private const val WORD_START: String = "=?UTF-8?B?"
    private const val WORD_END: String = "?="
    private const val FOLD: String = "\r\n "
    private const val SPECIALS: String = "()<>[]:;@\\,.\""

    fun unstructured(text: String): String {
        if (isPlain(text)) return text
        return encodedWords(text)
    }

    fun phrase(text: String): String {
        if (!isPlain(text)) return encodedWords(text)
        return text.takeIf { text.none { character -> character in SPECIALS } } ?: quoted(text)
    }

    fun quoted(text: String): String {
        val escaped = text.replace(oldValue = "\\", newValue = "\\\\")
        return "\"" + escaped.replace(oldValue = "\"", newValue = "\\\"") + "\""
    }

    fun isPlain(text: String): Boolean =
        !text.contains("=?") && text.all { character -> character in FIRST_PRINTABLE..LAST_PRINTABLE }

    private fun encodedWords(text: String): String =
        chunksOf(text).joinToString(FOLD) { chunk -> WORD_START + Base64.encode(chunk.encodeToByteArray()) + WORD_END }

    private fun chunksOf(text: String): List<String> {
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        var size = 0
        codePointsOf(text).forEach { codePoint ->
            val width = codePoint.encodeToByteArray().size
            if (size + width > MAX_WORD_BYTES) {
                chunks += current.toString()
                current.clear()
                size = 0
            }
            current.append(codePoint)
            size += width
        }
        chunks += current.toString()
        return chunks
    }

    private fun codePointsOf(text: String): List<String> {
        val points = mutableListOf<String>()
        var index = 0
        while (index < text.length) {
            val next = text.offsetByCodePoints(index, 1)
            points += text.substring(startIndex = index, endIndex = next)
            index = next
        }
        return points
    }
}
