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

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.imap.mime.codec.EncodedWords

internal object AddressList {
    private const val QUOTE: Char = '"'
    private const val QUOTE_TEXT: String = "\""
    private const val BACKSLASH: Char = '\\'
    private const val OPEN_ANGLE: Char = '<'
    private const val CLOSE_ANGLE: Char = '>'
    private const val OPEN_COMMENT: Char = '('
    private const val CLOSE_COMMENT: Char = ')'
    private const val GROUP: Char = ':'
    private val SEPARATORS: Set<Char> = setOf(',', ';')

    fun parse(text: String?): List<MailAddress> {
        val entries = entriesOf(withoutComments(text ?: return emptyList()))
        return entries.mapNotNull(::addressOf)
    }

    fun phraseOf(raw: String): String? {
        val trimmed = raw.trim()
        val stripped = trimmed.removeSurrounding(delimiter = QUOTE_TEXT)
        val unquoted = stripped.replace(oldValue = "$BACKSLASH$QUOTE", newValue = QUOTE_TEXT)
        return EncodedWords.decode(unquoted).takeIf { phrase -> phrase.isNotBlank() }
    }

    private fun entriesOf(text: String): List<String> {
        val scanner = Scanner()
        val entries = mutableListOf<String>()
        val current = StringBuilder()
        text.forEach { character ->
            val isTopLevel = scanner.isTopLevel
            scanner.advance(character)
            if (isTopLevel && character == GROUP) current.clear()
            if (isTopLevel && character in SEPARATORS) entries += current.toString()
            if (isTopLevel && character in SEPARATORS) current.clear()
            val isDelimiter = character == GROUP || character in SEPARATORS
            if (!isTopLevel || !isDelimiter) current.append(character)
        }
        return entries + current.toString()
    }

    private fun addressOf(entry: String): MailAddress? {
        val trimmed = entry.trim()
        if (trimmed.isEmpty()) return null
        return angleAddressOf(trimmed) ?: MailAddress(trimmed.removeSurrounding(QUOTE_TEXT))
    }

    private fun angleAddressOf(text: String): MailAddress? {
        val open = text.lastIndexOf(OPEN_ANGLE)
        if (open < 0) return null
        val close = text.indexOf(CLOSE_ANGLE, open).takeIf { index -> index > open } ?: text.length
        val address = text.substring(startIndex = open + 1, endIndex = close).trim()
        return MailAddress(address, phraseOf(text.substring(startIndex = 0, endIndex = open)))
    }

    private fun withoutComments(text: String): String {
        val result = StringBuilder()
        var depth = 0
        var isQuoted = false
        var previous = ' '
        text.forEach { character ->
            if (character == QUOTE && previous != BACKSLASH && depth == 0) isQuoted = !isQuoted
            if (!isQuoted && character == OPEN_COMMENT) depth += 1
            if (depth == 0) result.append(character)
            if (!isQuoted && character == CLOSE_COMMENT && depth > 0) depth -= 1
            previous = character
        }
        return result.toString()
    }

    private class Scanner {
        private var isQuoted = false

        private var isEscaped = false

        private var angles = 0

        val isTopLevel: Boolean get() = !isQuoted && angles == 0

        fun advance(character: Char) {
            val isAfterEscape = isEscaped
            isEscaped = isQuoted && character == BACKSLASH && !isAfterEscape
            if (character == QUOTE && !isAfterEscape) isQuoted = !isQuoted
            if (!isQuoted && character == OPEN_ANGLE) angles += 1
            if (!isQuoted && character == CLOSE_ANGLE && angles > 0) angles -= 1
        }
    }
}
