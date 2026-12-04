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

package com.davils.kourier.imap.protocol.command

import java.io.ByteArrayOutputStream

internal class CommandEncoding(private val isLiteralPlus: Boolean) {
    fun encode(tag: String, command: ImapCommand): EncodedCommand {
        val chunks = mutableListOf<ByteArray>()
        val current = ByteArrayOutputStream()
        current.write("$tag ${command.name}")
        command.arguments.forEach { argument ->
            current.write(SPACE)
            write(argument, current, chunks)
        }
        current.write(CRLF)
        chunks += current.toByteArray()
        return EncodedCommand(chunks)
    }

    private fun write(argument: ImapArgument, current: ByteArrayOutputStream, chunks: MutableList<ByteArray>) {
        when (argument) {
            is ImapArgument.Atom -> current.write(argument.text)
            is ImapArgument.Text -> text(argument.text, current, chunks)
            is ImapArgument.Literal -> literal(argument.bytes.toByteArray(), current, chunks)
            is ImapArgument.Items -> items(argument.arguments, current, chunks)
        }
    }

    private fun text(text: String, current: ByteArrayOutputStream, chunks: MutableList<ByteArray>) {
        if (!isQuotable(text)) return literal(text.encodeToByteArray(), current, chunks)
        val escaped = text.replace(oldValue = "\\", newValue = "\\\\").replace(oldValue = "\"", newValue = "\\\"")
        current.write("\"$escaped\"")
    }

    private fun literal(bytes: ByteArray, current: ByteArrayOutputStream, chunks: MutableList<ByteArray>) {
        val suffix = PLUS.takeIf { isLiteralPlus }.orEmpty()
        current.write("{${bytes.size}$suffix}$CRLF")
        if (!isLiteralPlus) {
            chunks += current.toByteArray()
            current.reset()
        }
        current.write(bytes)
    }

    private fun items(arguments: List<ImapArgument>, current: ByteArrayOutputStream, chunks: MutableList<ByteArray>) {
        current.write("(")
        arguments.forEachIndexed { index, argument ->
            if (index > 0) current.write(SPACE)
            write(argument, current, chunks)
        }
        current.write(")")
    }

    private fun ByteArrayOutputStream.write(text: String) {
        write(text.encodeToByteArray())
    }

    private fun isQuotable(text: String): Boolean =
        text.length <= MAX_QUOTED && text.all { character -> character.code in PRINTABLE }

    companion object {
        private const val SPACE: String = " "
        private const val PLUS: String = "+"
        private const val CRLF: String = "\r\n"
        private const val MAX_QUOTED: Int = 1000
        private val PRINTABLE: IntRange = 0x20..0x7E

        val DONE: ByteArray = "DONE$CRLF".encodeToByteArray()

        fun line(text: String): ByteArray = (text + CRLF).encodeToByteArray()
    }
}
