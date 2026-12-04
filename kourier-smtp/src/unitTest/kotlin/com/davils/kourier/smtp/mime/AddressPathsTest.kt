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

import com.davils.kourier.core.address.MailAddress
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val OPS: String = "ops@example.com"

class AddressPathsTest : FunSpec({
    context("paths") {
        test("turn an international domain into ascii") {
            AddressPaths.pathOf(MailAddress("ops@bücher.example"), isInternational = false) shouldBe
                "ops@xn--bcher-kva.example"
        }

        test("keep the address of an international mail") {
            AddressPaths.pathOf(MailAddress("jörg@bücher.example"), isInternational = true) shouldBe
                "jörg@bücher.example"
        }

        test("keep a domain that cannot be converted") {
            val label = "ä".repeat(INVALID_LABEL)

            AddressPaths.pathOf(MailAddress("ops@$label"), isInternational = false) shouldBe "ops@$label"
        }
    }

    context("mailboxes") {
        test("are the bare path without a name") {
            AddressPaths.mailboxOf(MailAddress(OPS), isInternational = false) shouldBe
                OPS
        }

        test("carry the name as a phrase") {
            AddressPaths.mailboxOf(MailAddress(address = OPS, name = "Ops, Team"), isInternational = false) shouldBe
                "\"Ops, Team\" <ops@example.com>"
        }
    }
})

private const val INVALID_LABEL: Int = 70
