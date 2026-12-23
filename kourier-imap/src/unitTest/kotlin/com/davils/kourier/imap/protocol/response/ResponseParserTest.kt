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

import com.davils.kourier.imap.fixture.parsed
import com.davils.kourier.imap.fixture.parsedWith
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.ImapResponse
import com.davils.kourier.imap.protocol.ImapResponseCode
import com.davils.kourier.imap.protocol.ImapStatus
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.textOrNull
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val SHALLOW: Int = 1
private const val EXISTS: Long = 18L
private const val SEQUENCE: Long = 12L
private const val SIZE: Long = 4286L

class ResponseParserTest : FunSpec({
    context("continuations") {
        test("carry their text") {
            parsed("+ idling") shouldBe ServerResponse.Continuation("idling")
        }

        test("may be empty") {
            parsed("+") shouldBe ServerResponse.Continuation("")
        }
    }

    context("tagged responses") {
        test("complete a command with a status, a code and a text") {
            val response = parsed("K0001 NO [NONEXISTENT] Mailbox doesn't exist")

            response shouldBe ServerResponse.Tagged(
                tag = "K0001",
                response = ImapResponse(
                    status = ImapStatus.No,
                    code = ImapResponseCode("NONEXISTENT", null),
                    text = "Mailbox doesn't exist",
                ),
            )
        }

        test("keep the text of a code") {
            val response = parsed(
                "a ok [APPENDUID 38505 3955] APPEND completed",
            ).shouldBeInstanceOf<ServerResponse.Tagged>()

            response.response.code shouldBe ImapResponseCode(name = "APPENDUID", text = "38505 3955")
            response.response.status shouldBe ImapStatus.Ok
        }

        test("are refused with a status that only an untagged response has") {
            shouldThrow<ImapProtocolException> { parsed("a BYE logging out") }
        }
    }

    context("untagged responses") {
        test("tell a status apart from data") {
            parsed(
                "* BYE closing",
            ).shouldBeInstanceOf<ServerResponse.Status>().response.status shouldBe ImapStatus.Bye
            parsed(
                "* PREAUTH ready",
            ).shouldBeInstanceOf<ServerResponse.Status>().response.status shouldBe ImapStatus.PreAuth
            parsed("* BAD bad").shouldBeInstanceOf<ServerResponse.Status>().response.status shouldBe ImapStatus.Bad
        }

        test("read numbered responses") {
            parsed("* 18 EXISTS") shouldBe ServerResponse.Numbered(EXISTS, "EXISTS", emptyList())
        }

        test("read data with atoms, numbers, strings and nil") {
            val response = parsed("""* LIST (\HasNoChildren \Sent) "/" NIL""")
            val (name, values) = response.shouldBeInstanceOf<ServerResponse.Data>()

            name shouldBe "LIST"
            values[0] shouldBe ImapValue.Items(listOf(ImapValue.Atom("\\HasNoChildren"), ImapValue.Atom("\\Sent")))
            values[1].textOrNull() shouldBe "/"
            values[2] shouldBe ImapValue.Nil
        }

        test("unescape quoted strings") {
            val data = parsed("""* LIST () "/" "a \"quoted\" \\ name"""").shouldBeInstanceOf<ServerResponse.Data>()

            data.values[2].textOrNull() shouldBe """a "quoted" \ name"""
        }

        test("keep a section with spaces inside its atom") {
            val fetch = parsed("* 12 FETCH (BODY[HEADER.FIELDS (SUBJECT DATE)] NIL RFC822.SIZE 4286)")
            val values = fetch.shouldBeInstanceOf<ServerResponse.Numbered>().values.single()

            values shouldBe ImapValue.Items(
                listOf(
                    ImapValue.Atom("BODY[HEADER.FIELDS (SUBJECT DATE)]"),
                    ImapValue.Nil,
                    ImapValue.Atom("RFC822.SIZE"),
                    ImapValue.Number(SIZE),
                ),
            )
        }

        test("take literals between the lines") {
            val fetch = parsedWith(
                lines = listOf("* 12 FETCH (UID 7 BODY[] {5}", ")"),
                literals = listOf("hello"),
            ).shouldBeInstanceOf<ServerResponse.Numbered>()

            fetch.number shouldBe SEQUENCE
            val items = fetch.values
                .single()
                .shouldBeInstanceOf<ImapValue.Items>()
                .values
            items.last().textOrNull() shouldBe "hello"
        }

        test("read an atom that only starts with digits as an atom") {
            val data = parsed("* SEARCH 12a 99999999999999999999").shouldBeInstanceOf<ServerResponse.Data>()

            data.values.map { value -> value.textOrNull() } shouldContainExactly
                listOf("12a", "99999999999999999999")
            data.values.all { value -> value is ImapValue.Atom } shouldBe true
        }
    }

    context("malformed responses") {
        test("are refused") {
            val broken = listOf(
                "* LIST (\\Sent",
                """* LIST () "/" "open""",
                """* LIST () "/" "escape\""",
                "* 1 FETCH (BODY[1 NIL)",
                "* 1 FETCH (BODY {5}",
                "* LIST ) x",
                "K1 OK [CODE",
                "*LIST",
            )
            broken.forEach { line -> shouldThrow<ImapProtocolException> { parsed(line) } }
        }

        test("are refused when they nest deeper than allowed") {
            shouldThrow<ImapProtocolException> { parsed("* X ((a))", maxDepth = SHALLOW) }
        }
    }
})
