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

package com.davils.kourier.imap.mime

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.imap.fixture.crlf
import com.davils.kourier.imap.fixture.lf
import com.davils.kourier.imap.mime.codec.QuotedPrintable
import com.davils.kourier.imap.mime.codec.TransferEncodings
import com.davils.kourier.imap.mime.header.AddressList
import com.davils.kourier.imap.mime.header.ContentField
import com.davils.kourier.imap.mime.header.MimeHead
import com.davils.kourier.imap.mime.parser.Boundaries
import com.davils.kourier.imap.mime.parser.MimeLimits
import com.davils.kourier.imap.mime.parser.MimeParser
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private const val PARTS: Int = 16
private const val DEPTH: Int = 4

private val parser: MimeParser = MimeParser(MimeLimits(maxParts = PARTS, maxDepth = DEPTH))

private fun bytes(text: String): ByteArray = text.encodeToByteArray()

private fun texts(parts: List<ByteArray>): List<String> = parts.map(ByteArray::decodeToString)

class MimeEdgeCasesTest : FunSpec({
    context("decoding") {
        test("keeps a carriage return that ends no line") {
            QuotedPrintable.decode(bytes("a=\rb")).decodeToString() shouldBe "a=\rb"
            QuotedPrintable.decode(bytes("a=\r")).decodeToString() shouldBe "a=\r"
        }

        test("keeps base64 it cannot decode") {
            TransferEncodings.decode("base64", bytes("a")).decodeToString() shouldBe "a"
        }
    }

    context("heads") {
        test("end at a carriage return and line feed only") {
            MimeHead.parse(bytes("A: b\rC: d\r\n\r\nbody")).value("A") shouldBe "b\rC: d"
            MimeHead.parse(bytes("A: b\r\n\rX")).value("A") shouldBe "b"
            MimeHead.parse(bytes("A: b\r")).value("A") shouldBe "b"
        }

        test("keep a continuation without a field as a line of its own") {
            MimeHead.parse(bytes(" lost: value\r\n\r\n")).value("lost") shouldBe "value"
        }
    }

    context("boundaries") {
        test("split parts that end with a line feed alone") {
            val body = bytes(lf("--x", "first", "--x", "second", "--x--"))

            texts(Boundaries.split(body, "x")) shouldContainExactly listOf("first", "second")
        }

        test("split parts right at the start") {
            texts(
                Boundaries.split(bytes(lf("--x", "--x", "only", "--x--")), "x"),
            ) shouldContainExactly listOf("", "only")
        }

        test("take a closing part without a line break") {
            texts(Boundaries.split(bytes("--x"), "x")) shouldContainExactly listOf("")
        }
    }

    context("parameters") {
        test("keep a lone quote and plain extended segments") {
            ContentField.parse("a/b; q=\"; r=\"x")?.parameter("q") shouldBe "\"; r=\"x"
            ContentField.parse("a/b; q=\"")?.parameter("q") shouldBe "\""
            ContentField.parse("a/b; n*0*=utf-8''a%; n*1=b; n*x=c")?.parameter("n") shouldBe "a%cb"
        }
    }

    context("addresses") {
        test("leave quotes and comments of names alone") {
            AddressList.parse("\"a (b)\" <a@example.com>, c@example.com)") shouldContainExactly listOf(
                MailAddress(address = "a@example.com", name = "a (b)"),
                MailAddress("c@example.com)"),
            )
            AddressList.parse("\"x > y\" <x@example.com>, z@example.com>") shouldContainExactly listOf(
                MailAddress(address = "x@example.com", name = "x > y"),
                MailAddress("z@example.com>"),
            )
            AddressList.parse(""""q\" (c)" <q@example.com>""").single().name shouldBe """q" (c)"""
            AddressList.parse("(say \"hi\") r@example.com").single().address shouldBe "r@example.com"
        }
    }

    context("parsing") {
        test("keeps a second html part and an inline part with a file name as attachments") {
            val mail = parser.parse(
                bytes(
                    crlf(
                        "Content-Type: multipart/mixed; boundary=m",
                        "",
                        "--m",
                        "Content-Type: text/html",
                        "",
                        "<p>1</p>",
                        "--m",
                        "Content-Type: text/html",
                        "",
                        "<p>2</p>",
                        "--m",
                        "Content-Type: image/png; name=a.png",
                        "Content-ID: <a>",
                        "",
                        "PNG",
                        "--m",
                        "Content-Type: text/plain",
                        "Content-Disposition: inline",
                        "Content-ID: <t>",
                        "",
                        "text",
                        "--m--",
                    ),
                ),
            )

            mail.html shouldBe "<p>1</p>"
            mail.attachments.map { attachment -> attachment.filename } shouldContainExactly listOf(null, "a.png")
            mail.text shouldBe "text"
            mail.inlines.size shouldBe 0
        }

        test("keeps a boundary of a single part") {
            val single = crlf("Content-Type: text/plain; boundary=x", "", "--x", "body")

            parser.parse(bytes(single)).text shouldBe crlf("--x", "body")
        }
    }
})
