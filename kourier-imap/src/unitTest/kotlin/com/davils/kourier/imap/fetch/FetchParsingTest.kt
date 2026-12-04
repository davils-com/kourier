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

package com.davils.kourier.imap.fetch

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.fixture.valueOf
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapDisposition
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.value.ImapValue
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.time.Instant

private const val SHALLOW: Int = 1
private const val UID: Long = 7L
private const val DEEP: Int = 8
private const val SIZE: Long = 3028L

private const val TEXT_PART: String = """("TEXT" "PLAIN" ("CHARSET" "utf-8") NIL NIL "QUOTED-PRINTABLE" 3028 92)"""
private const val FILE_PART: String =
    """("APPLICATION" "PDF" ("NAME" "a.pdf") "<id@x>" "=?UTF-8?Q?Ber=C3=Bccht?=" "BASE64" 10 NIL """ +
        """("ATTACHMENT" ("FILENAME*" "UTF-8''M%C3%A4rz.pdf")) NIL)"""
private const val MESSAGE_PART: String =
    """("MESSAGE" "RFC822" NIL NIL NIL "7BIT" 99 (NIL "inner" NIL NIL NIL NIL NIL NIL NIL NIL) """ +
        "$TEXT_PART 4 NIL \"INLINE\" NIL)"

private fun structureOf(text: String): ImapBodyStructure = BodyStructures(DEEP).of(valueOf(text))

class FetchParsingTest : FunSpec({
    context("body structures") {
        test("number a single part as the first part") {
            val structure = structureOf(TEXT_PART)
            val part = structure.shouldBeInstanceOf<ImapBodyStructure.Part>()

            part.section shouldBe "1"
            part.type shouldBe ContentType.TEXT_PLAIN
            part.parameters shouldBe mapOf("charset" to "utf-8")
            part.encoding shouldBe "quoted-printable"
            part.size shouldBe SIZE
            part.isAttachment shouldBe false
            part.filename.shouldBeNull()
        }

        test("number the parts of a multipart and of an attached message") {
            val structure = BodyStructures(
                DEEP,
            ).of(valueOf("""($TEXT_PART $FILE_PART $MESSAGE_PART "MIXED" ("BOUNDARY" "b"))"""))

            val multipart = structure.shouldBeInstanceOf<ImapBodyStructure.Multipart>()
            multipart.type shouldBe ContentType("multipart/mixed")
            multipart.parameters shouldBe mapOf("boundary" to "b")
            multipart.parts.map { part -> part.section } shouldContainExactly listOf("1", "2", "3", "3.1")
            val file = multipart.parts[1]
            file.id shouldBe "id@x"
            file.description shouldBe "Berücht"
            file.disposition shouldBe ImapDisposition("attachment", mapOf("filename" to "März.pdf"))
            file.filename shouldBe "März.pdf"
            file.isAttachment shouldBe true
            multipart.parts[2].nested.shouldNotBeNull()
        }

        test("fall back to defaults for missing values") {
            val structure = structureOf("(($TEXT_PART))").shouldBeInstanceOf<ImapBodyStructure.Multipart>()
            val bare = structureOf("(NIL NIL NIL NIL NIL NIL 0 0 NIL NIL)")

            structure.type shouldBe ContentType("multipart/mixed")
            bare.type shouldBe ContentType.TEXT_PLAIN
            bare.shouldBeInstanceOf<ImapBodyStructure.Part>().encoding shouldBe "7bit"
            bare.disposition.shouldBeNull()
        }

        test("ignore dispositions that are no list") {
            val part = structureOf("""("A" "B" NIL NIL NIL NIL 1 NIL "INLINE" NIL)""")
            val empty = structureOf("""("A" "B" (NIL "x") NIL NIL NIL 1 NIL () NIL)""")

            part.shouldBeInstanceOf<ImapBodyStructure.Part>().disposition.shouldBeNull()
            empty.shouldBeInstanceOf<ImapBodyStructure.Part>().disposition.shouldBeNull()
            empty.parameters shouldBe emptyMap()
        }

        test("skip unnamed and unpaired parameters") {
            val part = structureOf("""("A" "B" ("K" NIL "L") NIL NIL NIL 1)""")

            part.parameters shouldBe mapOf("k" to "")
        }

        test("refuse a structure nested deeper than allowed") {
            shouldThrow<ImapProtocolException> { BodyStructures(SHALLOW).of(valueOf("((($TEXT_PART)))")) }
        }
    }

    context("envelopes") {
        test("may lack a subject") {
            Envelopes.of(valueOf("(NIL NIL NIL NIL NIL NIL NIL NIL NIL NIL)")).subject.shouldBeNull()
        }

        test("read dates, decoded subjects, addresses and ids") {
            val envelope = Envelopes.of(
                valueOf(
                    """("Tue, 10 Nov 2026 09:30:00 +0100" "=?UTF-8?Q?St=C3=B6rung?=" """ +
                        """(("=?UTF-8?Q?J=C3=B6rg?=" NIL "joerg" "example.com")) NIL NIL """ +
                        """((NIL NIL "ops" "example.com") (NIL NIL "group" NIL) (NIL NIL NIL NIL)) NIL NIL """ +
                        """"<parent@x>" "<id@x>")""",
                ),
            )

            envelope.date shouldBe Instant.parse("2026-11-10T08:30:00Z")
            envelope.subject shouldBe "Störung"
            envelope.from shouldContainExactly listOf(MailAddress(address = "joerg@example.com", name = "Jörg"))
            envelope.to shouldContainExactly listOf(MailAddress("ops@example.com"))
            envelope.sender shouldBe emptyList()
            envelope.inReplyTo shouldBe "parent@x"
            envelope.messageId shouldBe "id@x"
        }
    }

    context("fetch attributes") {
        test("are read by their upper case name without peek") {
            val attributes = FetchAttributes.of(
                listOf(valueOf("""(uid 7 BODY.PEEK[1] "x" FLAGS (\Seen \Recent) odd)""")),
            )

            attributes["UID"] shouldBe ImapValue.Number(UID)
            attributes["BODY[1]"].shouldNotBeNull()
            Flags.of(attributes["FLAGS"]) shouldBe setOf(ImapFlag.SEEN)
            Flags.of(null) shouldBe emptySet()
            attributes["ODD"].shouldBeNull()
            shouldThrow<ImapProtocolException> { attributes.required("ENVELOPE") }
        }

        test("refuse an item without a name") {
            shouldThrow<ImapProtocolException> { FetchAttributes.of(listOf(valueOf("(NIL 1)"))) }
            FetchAttributes.of(emptyList())["UID"].shouldBeNull()
        }
    }
})
