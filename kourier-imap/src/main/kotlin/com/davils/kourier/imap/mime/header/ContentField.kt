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

package com.davils.kourier.imap.mime.header

import com.davils.kourier.imap.mime.codec.EncodedWords
import com.davils.kourier.imap.mime.codec.MimeCharsets
import java.io.ByteArrayOutputStream

internal class ContentField(val value: String, val parameters: Map<String, String>) {
    fun parameter(name: String): String? = parameters[name]

    companion object {
        private const val EXTENDED: Char = '*'
        private const val QUOTE: Char = '"'
        private const val SEPARATOR: Char = ';'
        private const val APOSTROPHE: Char = '\''
        private const val PERCENT: Char = '%'
        private const val HEX: Int = 16
        private const val ESCAPE_LENGTH: Int = 3

        fun parse(text: String?): ContentField? {
            val parts = split(text ?: return null)
            val value = parts.first().trim()
            val pairs = parts.drop(1).mapNotNull(::pairOf)
            return value.takeIf { found -> found.isNotEmpty() }?.let { found ->
                ContentField(
                    found.lowercase(),
                    combined(pairs),
                )
            }
        }

        private fun split(text: String): List<String> {
            val parts = mutableListOf<String>()
            val current = StringBuilder()
            var isQuoted = false
            text.forEach { character ->
                if (character == QUOTE) isQuoted = !isQuoted
                val isSeparator = character == SEPARATOR && !isQuoted
                if (isSeparator) parts += current.toString()
                if (isSeparator) current.clear()
                if (!isSeparator) current.append(character)
            }
            return parts + current.toString()
        }

        private fun pairOf(part: String): Pair<String, String>? {
            val equals = part.indexOf('=')
            if (equals < 0) return null
            val key = part.substring(startIndex = 0, endIndex = equals).trim()
            val value = part.substring(equals + 1).trim()
            return (key.lowercase() to unquoted(value)).takeIf { key.isNotEmpty() }
        }

        private fun unquoted(value: String): String {
            if (value.length < 2 || value.first() != QUOTE || value.last() != QUOTE) return value
            val inner = value.substring(startIndex = 1, endIndex = value.length - 1)
            return inner.replace(oldValue = "\\\"", newValue = "\"").replace(oldValue = "\\\\", newValue = "\\")
        }

        fun combined(pairs: List<Pair<String, String>>): Map<String, String> {
            val grouped = pairs.groupBy { (key, _) -> key.substringBefore(EXTENDED) }
            return grouped.mapValues { (_, entries) -> joined(entries) }
        }

        private fun joined(entries: List<Pair<String, String>>): String {
            val ordered = entries.sortedBy { (key, _) -> sectionOf(key) }
            if (ordered.none { (key, _) -> key.endsWith(EXTENDED) }) {
                return EncodedWords.decode(ordered.joinToString(separator = "") { (_, value) -> value })
            }
            return extended(ordered)
        }

        private fun extended(ordered: List<Pair<String, String>>): String {
            val first = ordered.first().second
            val charset = charsetOf(first)
            val bytes = ByteArrayOutputStream()
            ordered.forEachIndexed { index, (key, value) ->
                val text = withoutCharset(value).takeIf { index == 0 && charset != null } ?: value
                val segment = when (key.endsWith(EXTENDED)) {
                    true -> percentDecoded(text)
                    false -> text.encodeToByteArray()
                }
                bytes.write(segment)
            }
            return MimeCharsets.decode(bytes.toByteArray(), charset)
        }

        private fun charsetOf(value: String): String? {
            if (value.count { character -> character == APOSTROPHE } < 2) return null
            return value.substringBefore(APOSTROPHE)
        }

        private fun withoutCharset(value: String): String {
            val afterCharset = value.substringAfter(APOSTROPHE)
            return afterCharset.substringAfter(APOSTROPHE)
        }

        private fun percentDecoded(text: String): ByteArray {
            val bytes = ByteArrayOutputStream()
            var index = 0
            while (index < text.length) {
                val value = escapedAt(text, index)
                bytes.write(value ?: text[index].code)
                index += value?.let { ESCAPE_LENGTH } ?: 1
            }
            return bytes.toByteArray()
        }

        private fun escapedAt(text: String, index: Int): Int? {
            if (text[index] != PERCENT || index + ESCAPE_LENGTH > text.length) return null
            return text.substring(startIndex = index + 1, endIndex = index + ESCAPE_LENGTH).toIntOrNull(HEX)
        }

        private fun sectionOf(key: String): Int {
            val section = key.substringAfter(EXTENDED, missingDelimiterValue = "")
            return section.trimEnd(EXTENDED).toIntOrNull() ?: 0
        }
    }
}
