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

import com.davils.kourier.imap.fixture.crlf
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.ByteString

private const val LONG: Int = 1001

private fun chunksOf(command: ImapCommand, isLiteralPlus: Boolean = true): List<String> {
    val encoded = CommandEncoding(isLiteralPlus).encode("K1", command)
    return encoded.chunks.map { chunk -> chunk.decodeToString() }
}

class CommandEncodingTest : FunSpec({
    context("simple arguments") {
        test("write atoms as they are and quote texts") {
            val command = ImapCommand.of("LOGIN", ImapArgument.Text("kourier"), ImapArgument.Text("pa\"ss\\word"))

            chunksOf(command) shouldContainExactly listOf(crlf("""K1 LOGIN "kourier" "pa\"ss\\word"""", ""))
        }

        test("write lists in parentheses") {
            val flags = ImapArgument.Items(listOf(ImapArgument.Atom("\\Seen"), ImapArgument.Atom("\\Flagged")))
            val command = ImapCommand.of("UID STORE", ImapArgument.Atom("1:3"), ImapArgument.Atom("+FLAGS"), flags)

            chunksOf(command) shouldContainExactly listOf(crlf("""K1 UID STORE 1:3 +FLAGS (\Seen \Flagged)""", ""))
        }

        test("need no arguments") {
            chunksOf(ImapCommand("NOOP")) shouldContainExactly listOf("K1 NOOP\r\n")
        }
    }

    context("literals") {
        test("carry texts that cannot be quoted without waiting with literal+") {
            val command = ImapCommand.of("SEARCH", ImapArgument.Text("Störung"), ImapArgument.Text("line\r\nbreak"))

            chunksOf(command) shouldContainExactly listOf(crlf("K1 SEARCH {8+}", "Störung {11+}", "line", "break", ""))
        }

        test("split the command where the server must accept a literal first") {
            val command = ImapCommand.of(
                "APPEND",
                ImapArgument.Atom("INBOX"),
                ImapArgument.Literal(ByteString("hi".encodeToByteArray())),
            )

            val encoded = CommandEncoding(isLiteralPlus = false).encode("K1", command)

            encoded.chunks.map(
                ByteArray::decodeToString,
            ) shouldContainExactly listOf("K1 APPEND INBOX {2}\r\n", "hi\r\n")
            encoded.size shouldBe encoded.chunks.sumOf { chunk -> chunk.size.toLong() }
        }

        test("carry texts that are too long to quote") {
            val text = "a".repeat(LONG)

            chunksOf(
                ImapCommand.of("SEARCH", ImapArgument.Text(text)),
            ).single() shouldBe "K1 SEARCH {$LONG+}\r\n$text\r\n"
        }
    }

    context("commands") {
        test("hide the arguments of a sensitive command") {
            ImapCommand.of(ImapCommand.LOGIN, ImapArgument.Text("secret")).toString() shouldBe "LOGIN ****"
            ImapCommand("NOOP").isSensitive shouldBe false
            ImapCommand("NOOP").toString() shouldBe "NOOP []"
        }

        test("end idling with a line of its own") {
            CommandEncoding.DONE.decodeToString() shouldBe "DONE\r\n"
            CommandEncoding.line("abc").decodeToString() shouldBe "abc\r\n"
        }
    }
})
