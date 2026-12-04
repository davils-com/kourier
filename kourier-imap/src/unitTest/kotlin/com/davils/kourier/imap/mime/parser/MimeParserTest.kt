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

@file:OptIn(DavilsInternal::class)

package com.davils.kourier.imap.mime.parser

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.mime.ImapHeader
import com.davils.kourier.imap.mime.ImapHeaders
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val PARTS: Int = 16
private const val DEPTH: Int = 4
private const val FEW: Int = 2
private const val SHALLOW: Int = 1

private val parser: MimeParser = MimeParser(MimeLimits(maxParts = PARTS, maxDepth = DEPTH))

private fun mail(vararg lines: String): ByteArray = lines.joinToString("\r\n").encodeToByteArray()

private val related: ByteArray = mail(
    "Subject: =?UTF-8?Q?Gr=C3=BC=C3=9Fe?=",
    "Content-Type: multipart/related; boundary=\"r\"",
    "",
    "preamble",
    "--r",
    "Content-Type: text/html; charset=utf-8",
    "",
    "<img src=\"cid:a\">",
    "--r",
    "Content-Type: image/gif",
    "Content-ID: <a>",
    "",
    "GIF",
    "--r",
    "Content-Type: text/plain",
    "",
    "second text",
    "--r",
    "Content-Type: image/png",
    "Content-ID: <b>",
    "Content-Disposition: attachment",
    "",
    "PNG",
    "--r",
    "Content-Type: text/plain; name=\"notes.txt\"",
    "",
    "file",
    "--r--",
    "epilogue",
)

class MimeParserTest : FunSpec({
    context("a single part") {
        test("is the text of a message without a content type") {
            val parsed = parser.parse(mail("From: a@example.com", "Message-ID: <m@x>", "", "hello"))

            parsed.text shouldBe "hello"
            parsed.html.shouldBeNull()
            parsed.messageId shouldBe "m@x"
            parsed.from.single().address shouldBe "a@example.com"
            parsed.subject.shouldBeNull()
            parsed.date.shouldBeNull()
        }
    }

    context("related parts") {
        test("keep the first text and html and split inlines from attachments") {
            val parsed = parser.parse(related)

            parsed.subject shouldBe "Grüße"
            parsed.headers["subject"] shouldBe "Grüße"
            parsed.html shouldBe "<img src=\"cid:a\">"
            parsed.text shouldBe "second text"
            parsed.inlines.single().contentId shouldBe "a"
            parsed.inlines.single().type shouldBe ContentType.GIF
            parsed.attachments.map { attachment -> attachment.filename } shouldContainExactly listOf(null, "notes.txt")
            parsed.attachments.first().contentId shouldBe "b"
        }

        test("may end without a closing delimiter") {
            val open = mail("Content-Type: multipart/mixed; boundary=x", "", "--x", "", "first", "--x", "", "second")

            val attachments = parser.parse(open).attachments

            attachments.map { attachment -> attachment.content.toByteArray().decodeToString() } shouldContainExactly
                listOf("second")
        }

        test("may have no delimiter at all") {
            val empty = mail("Content-Type: multipart/mixed; boundary=x", "", "nothing")

            parser.parse(empty).attachments.shouldBeEmpty()
        }

        test("have no parts without a boundary") {
            val broken = parser.parse(mail("Content-Type: multipart/mixed", "", "body"))

            broken.attachments.shouldBeEmpty()
            broken.text.shouldBeNull()
        }
    }

    context("limits") {
        test("refuse more parts than allowed") {
            shouldThrow<MimeLimitException> { MimeParser(MimeLimits(maxParts = FEW, maxDepth = DEPTH)).parse(related) }
        }

        test("refuse deeper nesting than allowed") {
            val nested = mail(
                "Content-Type: multipart/mixed; boundary=a",
                "",
                "--a",
                "Content-Type: multipart/mixed; boundary=b",
                "",
                "--b",
                "",
                "deep",
                "--b--",
                "--a--",
            )

            shouldThrow<MimeLimitException> {
                MimeParser(
                    MimeLimits(maxParts = PARTS, maxDepth = SHALLOW),
                ).parse(nested)
            }
        }
    }

    context("headers") {
        test("find all values of a name without regard to case") {
            val headers = ImapHeaders(
                listOf(ImapHeader(name = "Received", value = "a"), ImapHeader(name = "received", value = "b")),
            )

            headers.all("RECEIVED") shouldContainExactly listOf("a", "b")
            headers["x"].shouldBeNull()
            headers shouldBe ImapHeaders(headers.entries)
            headers shouldNotBe ImapHeaders.EMPTY
            headers shouldNotBe "headers"
            headers.hashCode() shouldBe headers.entries.hashCode()
            headers.toString() shouldBe "ImapHeaders(${headers.entries})"
        }
    }
})
