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

package com.davils.kourier.smtp.mime

import com.davils.kourier.core.content.ContentType
import com.davils.kourier.smtp.fixture.rendered
import com.davils.kourier.smtp.message.MailPriority
import com.davils.kourier.smtp.message.mail
import com.davils.kourier.testing.smtp.TestMails
import com.davils.kourier.testing.smtp.testMail
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import kotlinx.io.bytestring.ByteString
import kotlin.io.encoding.Base64

private const val CRLF: String = "\r\n"
private const val BOUNCE: String = "bounce@example.com"
private const val AUDIT: String = "audit@example.com"
private const val REPORT: String = "\"report.pdf\""
private val pdf: ByteString = ByteString(0x25, 0x50, 0x44, 0x46)

private fun textOf(mail: RenderedMail): String = mail.data.decodeToString()

private fun unfolded(text: String): String = text.replace(oldValue = "$CRLF ", newValue = " ")

class MailRendererTest : FunSpec({
    context("the envelope") {
        test("returns from the sender and addresses every recipient") {
            val mail = rendered(
                testMail {
                    sender(BOUNCE)
                    bcc(AUDIT)
                },
            )

            mail.reversePath shouldBe BOUNCE
            mail.recipients.map { recipient -> recipient.address } shouldBe listOf(
                TestMails.TO,
                AUDIT,
            )
            mail.isInternational shouldBe false
            mail.size shouldBe mail.data.size.toLong()
        }

        test("is international when an address needs it") {
            rendered(testMail { cc("jörg@example.com") }).isInternational shouldBe true
        }

        test("renders without its content") {
            rendered().toString() shouldMatch Regex(
                """RenderedMail\(messageId=[0-9a-f]{32}@example.com, recipients=1, size=\d+\)""",
            )
        }
    }

    context("the headers") {
        test("describe the mail without its blind copies") {
            val text = textOf(
                rendered(
                    testMail {
                        replyTo(address = "help@example.com", name = "Help Desk")
                        cc("lead@example.com")
                        bcc(AUDIT)
                        header(name = "X-Rack", value = "R12 – Süd")
                    },
                ),
            )

            text shouldContain "Date: Mon, 9 Nov 2026 08:30:00 +0000\r\n"
            text shouldContain "From: kourier@example.com\r\n"
            text shouldContain "Reply-To: Help Desk <help@example.com>\r\n"
            text shouldContain "To: ops@example.com\r\n"
            text shouldContain "Cc: lead@example.com\r\n"
            text shouldContain "Subject: kourier test mail\r\n"
            text shouldContain "MIME-Version: 1.0\r\n"
            text shouldContain "X-Rack: =?UTF-8?B?"
            text shouldNotContain AUDIT
            text shouldNotContain "Sender:"
            text shouldNotContain "X-Priority"
        }

        test("leave out the recipients a mail only copies blindly") {
            val blind = mail {
                from(TestMails.FROM)
                bcc(AUDIT)
                text = "x"
            }
            val text = textOf(rendered(blind))

            text shouldNotContain "To:"
            text shouldNotContain AUDIT
        }

        test("name the sender when it differs from the author") {
            textOf(rendered(testMail { sender(BOUNCE) })) shouldContain "Sender: $BOUNCE$CRLF"
        }

        test("keep a given message id") {
            val mail = rendered(testMail { messageId = "fixed@example.com" })

            mail.messageId shouldBe "fixed@example.com"
            textOf(mail) shouldContain "Message-ID: <fixed@example.com>\r\n"
        }

        test("carry the priority") {
            textOf(rendered(testMail { priority = MailPriority.High })) shouldContain
                "X-Priority: 1 (Highest)${CRLF}Importance: high$CRLF"
            textOf(rendered(testMail { priority = MailPriority.Low })) shouldContain
                "X-Priority: 5 (Lowest)${CRLF}Importance: low$CRLF"
        }

        test("write an international address as it is") {
            textOf(rendered(testMail { to("jörg@exämple.com") })) shouldContain "jörg@exämple.com"
        }
    }

    context("the body") {
        test("is a single quoted printable part for text alone") {
            val text = textOf(rendered())

            text shouldContain
                "Content-Type: text/plain; charset=UTF-8${CRLF}Content-Transfer-Encoding: quoted-printable$CRLF$CRLF"
            text shouldEndWith "${TestMails.TEXT}\r\n"
            text shouldNotContain "multipart"
        }

        test("offers text and html as alternatives") {
            val text = textOf(rendered(testMail { html = "<p>hi</p>" }))

            unfolded(text) shouldContain "Content-Type: multipart/alternative; boundary=\"=_kourier_"
            text shouldContain "Content-Type: text/html; charset=UTF-8"
        }

        test("relates inline images to the html and mixes in attachments") {
            val text = textOf(
                rendered(
                    testMail {
                        text = null
                        html = "<img src=\"cid:logo\">"
                        inline("logo", pdf, ContentType.PNG)
                        attach("report.pdf", pdf, ContentType.PDF)
                        attach("Bericht März.pdf", pdf, ContentType.PDF)
                    },
                ),
            )

            unfolded(text) shouldContain "Content-Type: multipart/mixed; boundary="
            unfolded(text) shouldContain "Content-Type: multipart/related; boundary="
            text shouldContain "Content-ID: <logo>${CRLF}Content-Disposition: inline$CRLF"
            text shouldContain "Content-Type: application/pdf; name=$REPORT$CRLF"
            text shouldContain "Content-Disposition: attachment; filename=$REPORT$CRLF"
            text shouldContain "name=\"=?UTF-8?B?"
            text shouldContain "filename*=UTF-8''Bericht%20M%C3%A4rz.pdf"
            text shouldContain Base64.encode(pdf.toByteArray())
            text shouldNotContain "multipart/alternative"
        }
    }
})
