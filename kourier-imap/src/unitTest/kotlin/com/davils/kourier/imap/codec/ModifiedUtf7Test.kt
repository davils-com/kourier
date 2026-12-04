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

package com.davils.kourier.imap.codec

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ModifiedUtf7Test : FunSpec({
    context("encoding") {
        test("keeps printable ascii and escapes the ampersand") {
            ModifiedUtf7.encode("Sent & Drafts") shouldBe "Sent &- Drafts"
        }

        test("shifts everything else into modified base64") {
            ModifiedUtf7.encode("Störungen/März") shouldBe "St&APY-rungen/M&AOQ-rz"
            ModifiedUtf7.encode("日本語") shouldBe "&ZeVnLIqe-"
        }
    }

    context("decoding") {
        test("reverses the encoding") {
            listOf("Störungen/März", "Sent & Drafts", "日本語", "plain").forEach { name ->
                ModifiedUtf7.decode(ModifiedUtf7.encode(name)) shouldBe name
            }
        }

        test("keeps what is not encoded") {
            ModifiedUtf7.decode("Tom & Jerry") shouldBe "Tom & Jerry"
            ModifiedUtf7.decode("&%%%-") shouldBe "&%%%-"
            ModifiedUtf7.decode("&-") shouldBe "&"
        }
    }
})
