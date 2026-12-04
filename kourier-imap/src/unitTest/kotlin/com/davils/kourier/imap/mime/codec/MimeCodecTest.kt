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

package com.davils.kourier.imap.mime.codec

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private fun qp(text: String, isHeader: Boolean = false): String =
    QuotedPrintable.decode(text.encodeToByteArray(), isHeader).decodeToString()

private const val GREETING: String = "Grüße"

class MimeCodecTest : FunSpec({
    context("quoted printable") {
        test("decodes escapes and soft line breaks") {
            qp("gest=C3=B6rt=\r\nheute=\nso") shouldBe "gestörtheuteso"
        }

        test("keeps a broken escape as it is") {
            qp("a=ZZb=") shouldBe "a=ZZb="
            qp("a=4") shouldBe "a=4"
        }

        test("turns underscores into spaces only in headers") {
            qp("a_b", isHeader = true) shouldBe "a b"
            qp("a_b") shouldBe "a_b"
        }
    }

    context("encoded words") {
        test("decode base64 and q words and join neighbours") {
            EncodedWords.decode("=?UTF-8?B?U3TDtnJ1bmc=?= =?ISO-8859-1?Q?_an_R=E4ck?=") shouldBe "Störung an Räck"
        }

        test("keep a language and plain text around them") {
            EncodedWords.decode("Re: =?UTF-8*de?Q?Gr=C3=BC=C3=9Fe?=!") shouldBe "Re: Grüße!"
            EncodedWords.decode("plain") shouldBe "plain"
        }

        test("keep a word they cannot decode") {
            EncodedWords.decode("=?UTF-8?B?Q?=") shouldBe "=?UTF-8?B?Q?="
        }
    }

    context("charsets") {
        test("decode with the declared charset and fall back to utf-8") {
            MimeCharsets.decode("Gü".toByteArray(Charsets.ISO_8859_1), "iso-8859-1") shouldBe "Gü"
            MimeCharsets.decode(GREETING.encodeToByteArray(), "us-ascii") shouldBe GREETING
            MimeCharsets.decode(GREETING.encodeToByteArray(), "x-unknown") shouldBe GREETING
            MimeCharsets.decode(GREETING.encodeToByteArray(), null) shouldBe GREETING
        }
    }

    context("transfer encodings") {
        test("decode base64 and quoted printable and keep the rest") {
            TransferEncodings.decode("BASE64", "aGVs\r\nbG8=".encodeToByteArray()).decodeToString() shouldBe "hello"
            TransferEncodings.decode(" quoted-printable", "a=3Db".encodeToByteArray()).decodeToString() shouldBe "a=b"
            TransferEncodings.decode("8bit", "raw".encodeToByteArray()).decodeToString() shouldBe "raw"
            TransferEncodings.decode(null, "raw".encodeToByteArray()).decodeToString() shouldBe "raw"
        }
    }
})
