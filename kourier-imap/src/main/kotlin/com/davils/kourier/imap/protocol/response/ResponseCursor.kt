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

package com.davils.kourier.imap.protocol.response

import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.value.ImapValue

internal class ResponseCursor(private val raw: RawResponse, private val maxDepth: Int) {
    private var line = 0

    private var offset = 0

    private val current: ByteArray get() = raw.lines[line]

    val isAtEnd: Boolean get() = offset >= current.size && line == raw.lines.lastIndex

    fun peek(): Int = current.getOrNull(offset)?.toInt() ?: END

    fun skip(character: Char) {
        if (peek() != character.code) throw ImapProtocolException("The server sent no '$character' where one belongs")
        offset += 1
    }

    fun skipSpaces() {
        while (peek() == SPACE) offset += 1
    }

    fun atom(): String {
        val start = offset
        while (isAtomCharacter(peek())) offset += stepLength()
        if (offset == start) throw ImapProtocolException("The server sent no atom where one belongs")
        return current.copyOfRange(fromIndex = start, toIndex = offset).decodeToString()
    }

    fun rest(): String {
        val bytes = current.copyOfRange(fromIndex = minOf(a = offset, b = current.size), toIndex = current.size)
        val text = bytes.decodeToString()
        offset = current.size
        return text
    }

    fun until(vararg stops: Char): String {
        val start = offset
        while (stops.none { stop -> peek() == stop.code } && peek() != END) offset += 1
        return current.copyOfRange(fromIndex = start, toIndex = offset).decodeToString()
    }

    fun values(): List<ImapValue> {
        val values = mutableListOf<ImapValue>()
        skipSpaces()
        while (!isAtEnd) {
            values += value(depth = 0)
            skipSpaces()
        }
        return values
    }

    private fun value(depth: Int): ImapValue {
        val start = peek()
        if (start == OPEN) return items(depth + 1)
        return scalar(start)
    }

    private fun scalar(start: Int): ImapValue {
        if (start == QUOTE) return quoted()
        return literalOrAtom(start)
    }

    private fun literalOrAtom(start: Int): ImapValue {
        if (start == OPEN_BRACE) return literal()
        return atomic()
    }

    private fun items(depth: Int): ImapValue.Items {
        if (depth > maxDepth) throw ImapProtocolException("The server nested lists deeper than $maxDepth")
        skip('(')
        val values = mutableListOf<ImapValue>()
        skipSpaces()
        while (peek() != CLOSE) {
            if (peek() == END) throw ImapProtocolException(UNTERMINATED)
            values += value(depth)
            skipSpaces()
        }
        offset += 1
        return ImapValue.Items(values)
    }

    private fun quoted(): ImapValue.Text {
        offset += 1
        val bytes = mutableListOf<Byte>()
        while (peek() != QUOTE) {
            if (peek() == BACKSLASH) offset += 1
            if (peek() == END) throw ImapProtocolException("The server sent an unterminated quoted string")
            bytes += current[offset]
            offset += 1
        }
        offset += 1
        return ImapValue.Text(bytes.toByteArray())
    }

    private fun literal(): ImapValue.Text {
        val marker = until('}')
        offset += 1
        if (offset < current.size || line == raw.lines.lastIndex) {
            throw ImapProtocolException("The server sent a literal marker $marker} that announces no literal")
        }
        val literal = raw.literals[line]
        line += 1
        offset = 0
        return ImapValue.Text(literal)
    }

    private fun atomic(): ImapValue {
        val text = atom()
        if (text.equals(NIL, ignoreCase = true)) return ImapValue.Nil
        val number = text.takeIf { candidate -> candidate.length <= MAX_DIGITS && candidate.all(Char::isDigit) }
        return number?.let { digits -> ImapValue.Number(digits.toLong()) } ?: ImapValue.Atom(text)
    }

    private fun stepLength(): Int {
        if (peek() != OPEN_BRACKET) return 1
        return bracketLength()
    }

    private fun bracketLength(): Int {
        val closing = (offset until current.size).firstOrNull { index -> current[index].toInt() == CLOSE_BRACKET }
        val end = closing ?: throw ImapProtocolException("The server sent an unterminated section")
        return end - offset + 1
    }

    private fun isAtomCharacter(character: Int): Boolean = character > SPACE && character !in DELIMITERS

    private companion object {
        private const val END: Int = -1
        private const val SPACE: Int = ' '.code
        private const val OPEN: Int = '('.code
        private const val CLOSE: Int = ')'.code
        private const val QUOTE: Int = '"'.code
        private const val BACKSLASH: Int = '\\'.code
        private const val OPEN_BRACE: Int = '{'.code
        private const val OPEN_BRACKET: Int = '['.code
        private const val CLOSE_BRACKET: Int = ']'.code
        private const val DELETE: Int = 0x7F
        private const val MAX_DIGITS: Int = 18
        private const val NIL: String = "NIL"
        private const val UNTERMINATED: String = "The server sent an unterminated list"
        private val DELIMITERS: Set<Int> = setOf(OPEN, CLOSE, QUOTE, OPEN_BRACE, CLOSE_BRACKET, DELETE)
    }
}
