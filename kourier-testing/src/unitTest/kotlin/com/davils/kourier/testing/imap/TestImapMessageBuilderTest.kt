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

package com.davils.kourier.testing.imap

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.size.DataSize
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.mime.parser.MimeLimits
import com.davils.kourier.imap.mime.parser.MimeParser
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

private const val PARTS: Int = 8
private const val DEPTH: Int = 4

private val parser: MimeParser = MimeParser(MimeLimits(maxParts = PARTS, maxDepth = DEPTH))

class TestImapMessageBuilderTest : FunSpec({
    context("a test message") {
        test("is a plain text message by default") {
            val mail = parser.parse(testImapMessage().toByteArray())

            mail.subject shouldBe TestImapMessages.SUBJECT
            mail.text shouldBe TestImapMessages.TEXT
            mail.from.single().address shouldBe TestImapMessages.FROM
            mail.to.single().address shouldBe TestImapMessages.TO
            mail.messageId shouldBe TestImapMessages.MESSAGE_ID
            mail.cc shouldBe emptyList()
            mail.html.shouldBeNull()
        }

        test("carries html, attachments, copies, headers and an encoded subject") {
            val pdf = ByteString("%PDF".encodeToByteArray())
            val mail = parser.parse(
                testImapMessage {
                    subject = "Grüße"
                    html = "<p>hi</p>"
                    cc = listOf("lead@example.com")
                    date = Instant.parse("2026-01-02T03:04:05Z")
                    header(name = "X-Rack", value = "R12")
                    attach("report.pdf", pdf, ContentType.PDF)
                    attach("blob.bin", pdf)
                }.toByteArray(),
            )

            mail.subject shouldBe "Grüße"
            mail.html shouldBe "<p>hi</p>"
            mail.cc.single().address shouldBe "lead@example.com"
            mail.date shouldBe Instant.parse("2026-01-02T03:04:05Z")
            mail.headers["X-Rack"] shouldBe "R12"
            mail.attachments.map { attachment -> attachment.type } shouldContainExactly
                listOf(ContentType.PDF, ContentType.OCTET_STREAM)
            mail.attachments.first().content shouldBe pdf
            val attachment = TestImapAttachment(filename = "a", type = ContentType.PDF, content = pdf)
            val copy = TestImapAttachment(filename = "a", type = ContentType.PDF, content = pdf)

            attachment.filename shouldBe "a"
            attachment shouldBe copy
            attachment.hashCode() shouldBe copy.hashCode()
            attachment.toString() shouldBe copy.toString()
            attachment.equals("a") shouldBe false
            DataSize.ZERO.bytes shouldBe 0L
        }
    }
})
