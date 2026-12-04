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
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val ADDRESS: String = "jane@example.com"
private const val NAME: String = "Jane"

class MailAddressEqualityTest : FunSpec({
    context("equality") {
        test("compares the address and the display name") {
            MailAddress(address = ADDRESS, name = NAME) shouldBe MailAddress(address = ADDRESS, name = NAME)
            MailAddress(address = ADDRESS, name = NAME) shouldNotBe MailAddress(address = ADDRESS)
            MailAddress(address = ADDRESS) shouldNotBe MailAddress(address = "john@example.com")
            MailAddress(address = ADDRESS).equals(ADDRESS) shouldBe false
        }

        test("hashes equal addresses alike") {
            val first = MailAddress(address = ADDRESS, name = NAME)
            val second = MailAddress(address = ADDRESS, name = NAME)

            first.hashCode() shouldBe second.hashCode()
            MailAddress(address = ADDRESS).hashCode() shouldBe MailAddress(address = ADDRESS).hashCode()
        }
    }

    context("rendering") {
        test("shows the address and the display name") {
            MailAddress(address = ADDRESS, name = NAME).toString() shouldBe "MailAddress(address=$ADDRESS, name=$NAME)"
            MailAddress(address = ADDRESS).toString() shouldBe "MailAddress(address=$ADDRESS, name=none)"
            MailAddress(address = ADDRESS, name = "a\rb").isValid shouldBe false
        }
    }
})
