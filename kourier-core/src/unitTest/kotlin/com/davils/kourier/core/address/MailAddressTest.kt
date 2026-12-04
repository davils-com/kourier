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

package com.davils.kourier.core.address

import io.kotest.core.spec.style.FunSpec
import io.kotest.inspectors.forAll
import io.kotest.matchers.shouldBe

private const val OPS: String = "ops@example.com"
private const val LONG_LABEL: Int = 60
private const val TOO_LONG_LABEL: Int = 64
private const val TOO_LONG_LOCAL_PART: Int = 65

class MailAddressTest : FunSpec({
    context("parts") {
        test("splits the address at its last at sign") {
            val address = MailAddress("\"odd@local\"@example.com")

            address.localPart shouldBe "\"odd@local\""
            address.domain shouldBe "example.com"
        }

        test("has no domain without an at sign") {
            MailAddress("nobody").domain shouldBe ""
        }

        test("is international only when its local part leaves ascii") {
            MailAddress("jörg@example.com").isInternational shouldBe true
            MailAddress("joerg@exämple.com").isInternational shouldBe false
        }
    }

    context("valid addresses") {
        test("are accepted, with or without a display name") {
            listOf(
                OPS,
                "first.last+tag@sub.example.com",
                "jörg@exämple.de",
                "admin@localhost",
                "x@a-b.example",
            ).forAll { address -> MailAddress(address, "Ops Team").isValid shouldBe true }
        }
    }

    context("invalid addresses") {
        test("are refused") {
            listOf(
                "",
                "@example.com",
                "ops@",
                "ops",
                "ops @example.com",
                ".ops@example.com",
                "ops..x@example.com",
                "ops@-example.com",
                "ops@example..com",
                "ops@" + "a".repeat(TOO_LONG_LABEL) + ".com",
                "a".repeat(TOO_LONG_LOCAL_PART) + "@example.com",
                "a@" +
                    listOf(
                        "b",
                        "c",
                        "d",
                        "e",
                        "f",
                    ).joinToString(".") { letter -> letter.repeat(LONG_LABEL) } +
                    ".com",
            ).forAll { address -> MailAddress(address).isValid shouldBe false }
        }

        test("needs no display name") {
            MailAddress(OPS).isValid shouldBe true
        }

        test("a display name may not break the line") {
            MailAddress(address = OPS, name = "Ops\r\nBcc: x").isValid shouldBe false
        }
    }
})
