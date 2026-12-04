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
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe

private const val MAX_LINE: Int = 76
private const val LONG: Int = 200

private const val CRLF: String = "\r\n"

class QuotedPrintableTest : FunSpec({
    context("encoding") {
        test("keeps printable ascii as it is") {
            QuotedPrintable.encode("Port Gi0/1 is down.") shouldBe "Port Gi0/1 is down."
        }

        test("escapes the equals sign and everything beyond ascii") {
            QuotedPrintable.encode("a=b ä") shouldBe "a=3Db =C3=A4"
        }

        test("escapes a blank at the end of a line, but not inside it") {
            QuotedPrintable.encode("end \nmid dle\t") shouldBe "end=20\r\nmid dle=09"
        }

        test("turns every line break into CRLF") {
            QuotedPrintable.encode("a${CRLF}b\rc\nd") shouldBe listOf("a", "b", "c", "d").joinToString(CRLF)
        }

        test("breaks long lines softly and never splits an escape") {
            val encoded = QuotedPrintable.encode("ä".repeat(LONG))

            encoded.split("\r\n").forAll { line -> line.length shouldBeLessThanOrEqual MAX_LINE }
            encoded.replace(oldValue = "=\r\n", newValue = "") shouldBe "=C3=A4".repeat(LONG)
        }
    }
})
