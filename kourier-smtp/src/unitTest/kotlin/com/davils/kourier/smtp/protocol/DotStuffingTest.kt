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

package com.davils.kourier.smtp.protocol

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs

private fun linesOf(vararg lines: String): String = lines.joinToString(separator = "") { line -> "$line\r\n" }

private fun stuffed(text: String): String = DotStuffing.stuffed(text.encodeToByteArray()).decodeToString()

class DotStuffingTest : FunSpec({
    context("stuffing") {
        test("doubles a dot at the start of every line") {
            stuffed(linesOf(".first", "mid.dle", ".", "..x")) shouldBe linesOf("..first", "mid.dle", "..", "...x")
        }

        test("returns data without such dots unchanged") {
            val data = "plain\r\ntext\r\n".encodeToByteArray()

            DotStuffing.stuffed(data) shouldBeSameInstanceAs data
        }

        test("ends the data with a lone dot") {
            DotStuffing.TERMINATOR.decodeToString() shouldBe ".\r\n"
        }
    }
})
