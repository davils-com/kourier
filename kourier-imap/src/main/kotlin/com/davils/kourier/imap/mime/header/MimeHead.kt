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

import com.davils.kourier.imap.mime.ImapHeader

internal class MimeHead(val raw: List<ImapHeader>, val bodyStart: Int) {
    fun value(name: String): String? = raw.firstOrNull { header -> header.name.equals(name, ignoreCase = true) }?.value

    companion object {
        private const val LINE_FEED: Byte = '\n'.code.toByte()
        private const val CARRIAGE_RETURN: Byte = '\r'.code.toByte()
        private const val SPACE: Char = ' '
        private const val TAB: Char = '\t'
        private const val CRLF_LENGTH: Int = 2

        fun parse(bytes: ByteArray): MimeHead {
            val end = headerEnd(bytes)
            val text = bytes.copyOfRange(fromIndex = 0, toIndex = end.first).decodeToString()
            return MimeHead(headersOf(text), end.second)
        }

        private fun headerEnd(bytes: ByteArray): Pair<Int, Int> {
            var index = 0
            while (index < bytes.size) {
                val blank = blankLineLength(bytes, index)
                if (blank > 0) return index to index + blank
                index = nextLineStart(bytes, index)
            }
            return bytes.size to bytes.size
        }

        private fun blankLineLength(bytes: ByteArray, index: Int): Int {
            if (bytes[index] == LINE_FEED) return 1
            val isCrLf = bytes[index] == CARRIAGE_RETURN && bytes.getOrNull(index + 1) == LINE_FEED
            return CRLF_LENGTH.takeIf { isCrLf } ?: 0
        }

        private fun nextLineStart(bytes: ByteArray, index: Int): Int {
            val feed = (index until bytes.size).firstOrNull { position -> bytes[position] == LINE_FEED }
            return (feed ?: bytes.lastIndex) + 1
        }

        private fun headersOf(text: String): List<ImapHeader> {
            val lines = text.split('\n').map { line -> line.removeSuffix("\r") }
            val unfolded = lines.fold(emptyList<String>(), ::unfolded)
            return unfolded.mapNotNull(::headerOf)
        }

        private fun unfolded(fields: List<String>, line: String): List<String> {
            val isContinuation = line.firstOrNull() == SPACE || line.firstOrNull() == TAB
            if (!isContinuation || fields.isEmpty()) return fields + line
            return fields.dropLast(1) + (fields.last() + line)
        }

        private fun headerOf(field: String): ImapHeader? {
            val colon = field.indexOf(':')
            if (colon <= 0) return null
            return ImapHeader(
                name = field.substring(startIndex = 0, endIndex = colon).trim(),
                value = field.substring(colon + 1).trim(),
            )
        }
    }
}
