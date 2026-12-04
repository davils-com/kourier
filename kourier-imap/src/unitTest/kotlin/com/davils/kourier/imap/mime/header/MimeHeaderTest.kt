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

package com.davils.kourier.imap.mime.header

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.imap.fixture.crlf
import com.davils.kourier.imap.mime.ImapHeader
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlin.time.Instant

private val EXPECTED: Instant = Instant.parse("2026-11-10T08:30:00Z")
private const val SENT: String = "Tue, 10 Nov 2026 09:30:00 +0100"

class MimeHeaderTest : FunSpec({
    context("heads") {
        test("unfold continued fields and skip lines without a name") {
            val text = crlf("Subject: a", "  b", "broken", "\tlost", ":x", "", "body")
            val head = MimeHead.parse(text.encodeToByteArray())

            head.raw shouldContainExactly listOf(ImapHeader(name = "Subject", value = "a  b"))
            head.value("subject") shouldBe "a  b"
        }

        test("end at a blank line of a line feed alone") {
            val head = MimeHead.parse("To: a@example.com\n\nbody".encodeToByteArray())

            head.value("To") shouldBe "a@example.com"
            head.bodyStart shouldBe "To: a@example.com\n\n".length
        }

        test("may have no body or no headers") {
            MimeHead.parse("X: y".encodeToByteArray()).bodyStart shouldBe "X: y".length
            MimeHead.parse("\r\nbody".encodeToByteArray()).raw.shouldBeEmpty()
            val complete = crlf("A: b", "Content: x", "", "")
            MimeHead.parse(complete.encodeToByteArray()).bodyStart shouldBe complete.length
        }
    }

    context("content fields") {
        test("read a value with quoted and extended parameters") {
            val field = ContentField.parse(
                """Attachment; filename*0*=UTF-8''Bericht%20M%C3%A4rz; filename*1=".pdf"; size=12; x="a;b\"c"""",
            )

            field?.value shouldBe "attachment"
            field?.parameter("filename") shouldBe "Bericht März.pdf"
            field?.parameter("size") shouldBe "12"
            field?.parameter("x") shouldBe "a;b\"c"
        }

        test("decode a single extended parameter and encoded words") {
            ContentField.parse("text/plain; name*=iso-8859-1'de'M%E4rz")?.parameter("name") shouldBe "März"
            ContentField.parse("text/plain; name=\"=?UTF-8?Q?M=C3=A4rz?=\"")?.parameter("name") shouldBe "März"
            ContentField.parse("text/plain; name*=%zz")?.parameter("name") shouldBe "%zz"
        }

        test("ignore broken parameters and refuse a missing value") {
            ContentField.parse("text/plain; =x; broken")?.parameters shouldBe emptyMap()
            ContentField.parse(" ; a=b").shouldBeNull()
            ContentField.parse(null).shouldBeNull()
        }
    }

    context("address lists") {
        test("read names, comments, groups and plain addresses") {
            val addresses = AddressList.parse(
                "\"Ops, Team\" <ops@example.com>, a@example.com (Admin), Friends: b@example.com, " +
                    """=?UTF-8?Q?J=C3=B6rg?= <j@example.com>;, <c@example.com>, "d\"q" <d@example.com>, ,""",
            )

            addresses shouldContainExactly listOf(
                MailAddress(address = "ops@example.com", name = "Ops, Team"),
                MailAddress("a@example.com"),
                MailAddress("b@example.com"),
                MailAddress(address = "j@example.com", name = "Jörg"),
                MailAddress("c@example.com"),
                MailAddress(address = "d@example.com", name = "d\"q"),
            )
        }

        test("are empty without a value") {
            AddressList.parse(null).shouldBeEmpty()
            AddressList.parse("<open@example.com").single().address shouldBe "open@example.com"
            AddressList.parse("(a (nested) comment) x@example.com").single().address shouldBe "x@example.com"
        }
    }

    context("dates") {
        test("are read with numeric and named zones") {
            MailDates.parse(SENT) shouldBe EXPECTED
            MailDates.parse("10 Nov 2026 03:30 EST") shouldBe EXPECTED
            MailDates.parse("10 Nov 2026 08:30:00 -0130") shouldBe Instant.parse("2026-11-10T10:00:00Z")
            MailDates.parse("10 Nov 2026 08:30:00") shouldBe EXPECTED
            MailDates.parse("10 Nov 2026 08:30:00 XYZ") shouldBe EXPECTED
        }

        test("complete short years") {
            MailDates.parse("1 Jan 26 00:00:00 GMT") shouldBe Instant.parse("2026-01-01T00:00:00Z")
            MailDates.parse("1 Jan 99 00:00:00 GMT") shouldBe Instant.parse("1999-01-01T00:00:00Z")
            MailDates.parse("1 Jan 126 00:00:00 GMT") shouldBe Instant.parse("2026-01-01T00:00:00Z")
        }

        test("are refused when they cannot be read") {
            MailDates.parse(null).shouldBeNull()
            MailDates.parse("someday").shouldBeNull()
            MailDates.parse("1 Foo 2026 00:00:00 GMT").shouldBeNull()
            MailDates.parse("1 Jan 2026 25:00:00 GMT").shouldBeNull()
        }
    }
})
