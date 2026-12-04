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
import io.kotest.matchers.string.shouldStartWith
import kotlin.io.encoding.Base64

private const val MAX_WORD: Int = 75
private const val LONG: Int = 40

class HeaderEncodingTest : FunSpec({
    context("unstructured text") {
        test("keeps plain ascii and nothing") {
            HeaderEncoding.unstructured("Port down") shouldBe "Port down"
            HeaderEncoding.unstructured("") shouldBe ""
        }

        test("encodes text beyond ascii as encoded words") {
            HeaderEncoding.unstructured("Störung") shouldBe "=?UTF-8?B?U3TDtnJ1bmc=?="
        }

        test("encodes text that already looks like an encoded word") {
            HeaderEncoding.unstructured("=?x?=") shouldStartWith "=?UTF-8?B?"
        }

        test("splits long text into words that each decode on their own") {
            val text = "Störung 🔥 ".repeat(LONG)
            val words = HeaderEncoding.unstructured(text).split("\r\n ")

            words.forAll { word -> word.length shouldBeLessThanOrEqual MAX_WORD }
            words.joinToString("") { word -> decoded(word) } shouldBe text
        }
    }

    context("phrases") {
        test("keeps a plain name") {
            HeaderEncoding.phrase("Ops Team") shouldBe "Ops Team"
        }

        test("quotes a name with specials and escapes quotes and backslashes") {
            HeaderEncoding.phrase("""Ops, "Team" \ Lead""") shouldBe """"Ops, \"Team\" \\ Lead""""
        }

        test("encodes a name beyond ascii") {
            HeaderEncoding.phrase("Jörg") shouldBe "=?UTF-8?B?SsO2cmc=?="
        }
    }
})

private fun decoded(word: String): String {
    val payload = word.removePrefix("=?UTF-8?B?").removeSuffix("?=")
    return Base64.decode(payload).decodeToString()
}
