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
import io.kotest.inspectors.forAll
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe

private const val MAX_LINE: Int = 78
private const val WORDS: Int = 30

private const val SUBJECT: String = "Subject"

class HeaderLinesTest : FunSpec({
    context("a header line") {
        test("stays on one line when it is short") {
            HeaderLines.line(name = SUBJECT, value = "Port down") shouldBe "Subject: Port down"
        }

        test("is folded at spaces when it is long") {
            val value = List(WORDS) { index -> "word$index" }.joinToString(" ")
            val folded = HeaderLines.line(SUBJECT, value)

            folded.split("\r\n").forAll { line -> line.length shouldBeLessThan MAX_LINE }
            folded.replace(oldValue = "\r\n ", newValue = " ") shouldBe "Subject: $value"
        }

        test("keeps a value that was folded already") {
            val value = "a".repeat(MAX_LINE) + "\r\n b"

            HeaderLines.line(SUBJECT, value) shouldBe "Subject: $value"
        }
    }
})
