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
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val OK: Int = 250
private const val LIMIT: Long = 1024

private fun capabilitiesOf(vararg lines: String): Capabilities =
    Capabilities.of(SmtpReply(OK, listOf("fake.example") + lines))

class CapabilitiesTest : FunSpec({
    context("an extended greeting") {
        test("names every extension the server offers") {
            val capabilities = capabilitiesOf(
                "STARTTLS",
                "pipelining",
                "SMTPUTF8",
                "8BITMIME",
                "AUTH plain LOGIN",
                "SIZE 1024",
            )

            capabilities.isStartTlsOffered shouldBe true
            capabilities.isPipeliningOffered shouldBe true
            capabilities.isSmtpUtf8Offered shouldBe true
            capabilities.isEightBitMimeOffered shouldBe true
            capabilities.authentication shouldBe setOf("PLAIN", "LOGIN")
            capabilities.sizeLimit shouldBe LIMIT
        }

        test("reads the old form of the authentication line") {
            capabilitiesOf("AUTH=LOGIN").authentication shouldBe setOf("LOGIN")
        }

        test("has no limit when the size is missing, zero or not a number") {
            capabilitiesOf("SIZE").sizeLimit.shouldBeNull()
            capabilitiesOf("SIZE 0").sizeLimit.shouldBeNull()
            capabilitiesOf("SIZE many").sizeLimit.shouldBeNull()
        }

        test("ignores empty lines and renders its keywords") {
            capabilitiesOf("", "STARTTLS").toString() shouldBe "Capabilities([STARTTLS])"
        }
    }

    context("a basic greeting") {
        test("offers nothing") {
            Capabilities.NONE.isStartTlsOffered shouldBe false
            Capabilities.NONE.authentication.shouldBeEmpty()
            Capabilities.NONE.sizeLimit.shouldBeNull()
        }
    }
})
