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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val CRLF: String = "\r\n"

class MimeTextTest : FunSpec({
    context("rendering") {
        test("writes a leaf as its headers, a blank line and its body") {
            MimeText.of(MimePart.Leaf(listOf("A: 1", "B: 2"), "body")) shouldBe "A: 1${CRLF}B: 2$CRLF${CRLF}body"
        }

        test("delimits the parts of a multipart and closes it") {
            val part = MimePart.Multipart(
                subtype = "mixed",
                boundary = "b",
                parts = listOf(MimePart.Leaf(listOf("A: 1"), "one"), MimePart.Leaf(listOf("A: 2"), "two")),
            )

            MimeText.of(part) shouldBe "Content-Type: multipart/mixed; boundary=\"b\"$CRLF$CRLF" +
                "--b${CRLF}A: 1$CRLF${CRLF}one$CRLF--b${CRLF}A: 2$CRLF${CRLF}two$CRLF--b--"
        }
    }
})
