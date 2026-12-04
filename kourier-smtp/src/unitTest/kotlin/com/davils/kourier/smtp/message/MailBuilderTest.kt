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

package com.davils.kourier.smtp.message

import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.content.ContentType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.io.bytestring.ByteString

private val content: ByteString = ByteString(1, 2, 3)

private fun codes(block: MailBuilder.() -> Unit): List<ViolationCode> {
    val builder = MailBuilder()
    builder.block()
    return builder.validate().violations.map { violation -> violation.code }
}

private fun paths(block: MailBuilder.() -> Unit): List<String> {
    val builder = MailBuilder()
    builder.block()
    return builder.validate().violations.map { violation -> violation.path.toString() }
}

private const val FROM: String = "kourier@example.com"
private const val TO: String = "ops@example.com"
private const val AUDIT: String = "audit@example.com"
private const val SUBJECT: String = "Port down"
private const val HTML: String = "<p>html</p>"

class MailBuilderTest : FunSpec({
    context("a valid mail") {
        test("keeps everything it was given") {
            val built = mail {
                from(address = FROM, name = "kourier")
                sender("bounce@example.com")
                replyTo("help@example.com")
                to(TO)
                cc("lead@example.com")
                bcc(AUDIT)
                subject = SUBJECT
                text = "text"
                html = HTML
                priority = MailPriority.High
                messageId = "id@example.com"
                attach("report.pdf", content, ContentType.PDF)
                inline("logo", content, ContentType.PNG)
                header(name = "X-Rack", value = "R12")
            }

            built.from shouldBe MailAddress(address = FROM, name = "kourier")
            built.sender shouldBe MailAddress("bounce@example.com")
            built.replyTo shouldContainExactly listOf(MailAddress("help@example.com"))
            built.subject shouldBe SUBJECT
            built.text shouldBe "text"
            built.html shouldBe HTML
            built.priority shouldBe MailPriority.High
            built.messageId shouldBe "id@example.com"
            built.attachments shouldContainExactly listOf(
                MailAttachment("report.pdf", content, ContentType.PDF),
            )
            built.inlines shouldContainExactly listOf(MailInline("logo", content, ContentType.PNG))
            built.headers shouldContainExactly listOf(MailHeader(name = "X-Rack", value = "R12"))
        }

        test("addresses every recipient once, blind copies included") {
            val built = mail {
                from(FROM)
                to(TO)
                cc(TO)
                bcc(AUDIT)
                text = "text"
            }

            built.recipients.map { recipient -> recipient.address } shouldContainExactly
                listOf(TO, AUDIT)
        }

        test("renders without its content") {
            val built = mail {
                from(FROM)
                to(TO)
                subject = SUBJECT
                text = "secret body"
            }

            built.toString() shouldBe
                "Mail(from=MailAddress(address=$FROM, name=none), " +
                "recipients=1, subject=$SUBJECT)"
            built.toString() shouldNotContain "secret body"
        }

        test("accepts an html body alone") {
            codes {
                from(FROM)
                to(TO)
                html = HTML
            }.shouldBeEmpty()
        }
    }

    context("an invalid mail") {
        test("reports every problem at once") {
            val reported = codes {
                to("not an address")
                subject = "line\r\nBcc: victim@example.com"
                attach(" ", content, ContentType("pdf"))
                inline("bad id", content, ContentType.PNG)
                header(name = "Subject", value = "x")
                header(name = "X Bad", value = "x\n")
                messageId = "no-domain"
            }

            reported shouldContainExactlyInAnyOrder listOf(
                ViolationCode.REQUIRED,
                MailViolationCodes.INVALID_ADDRESS,
                MailViolationCodes.HEADER_INJECTION,
                MailViolationCodes.NO_BODY,
                MailViolationCodes.INVALID_CONTENT_TYPE,
                MailViolationCodes.INVALID_ATTACHMENT,
                MailViolationCodes.INVALID_CONTENT_ID,
                MailViolationCodes.RESERVED_HEADER,
                MailViolationCodes.INVALID_HEADER,
                MailViolationCodes.HEADER_INJECTION,
                MailViolationCodes.INVALID_MESSAGE_ID,
            )
        }

        test("names the path of each problem") {
            val reported = paths {
                from(address = FROM, name = "line\nbreak")
                sender("bad")
                replyTo("bad")
                to(TO)
                cc("bad")
                bcc("bad")
                text = "text"
            }

            reported shouldContainExactly listOf(
                "from.name",
                "sender.address",
                "replyTo[0].address",
                "cc[0].address",
                "bcc[0].address",
            )
        }

        test("keeps attachment names on one line") {
            codes {
                from(FROM)
                to(TO)
                text = "text"
                attach("a\nb.pdf", content, ContentType.PDF)
            } shouldContainExactly listOf(MailViolationCodes.INVALID_ATTACHMENT)
        }

        test("needs a recipient") {
            codes {
                from(FROM)
                text = "text"
            } shouldContainExactly listOf(MailViolationCodes.NO_RECIPIENT)
        }

        test("does not repeat a content id") {
            codes {
                from(FROM)
                to(TO)
                html = "<img src=\"cid:logo\">"
                inline("logo", content, ContentType.PNG)
                inline("logo", content, ContentType.PNG)
            } shouldContainExactly listOf(ViolationCode.DUPLICATE)
        }

        test("cannot be built and cannot be read") {
            shouldThrow<ValidationException> { mail { text = "text" } }
            shouldThrow<IllegalStateException> { Mail(MailBuilder()).from }
        }

        test("renders without a sender") {
            Mail(MailBuilder()).toString() shouldBe "Mail(from=none, recipients=0, subject=)"
        }
    }
})
