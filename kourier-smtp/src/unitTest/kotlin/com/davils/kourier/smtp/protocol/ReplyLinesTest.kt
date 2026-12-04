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

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val OK: Int = 250

class ReplyLinesTest : FunSpec({
    context("the last line") {
        test("has a space or nothing after the code") {
            ReplyLines.isLast("250 ok") shouldBe true
            ReplyLines.isLast("250") shouldBe true
            ReplyLines.isLast("250-more") shouldBe false
        }
    }

    context("parsing") {
        test("reads the code and the text of every line") {
            ReplyLines.parse(listOf("250-first", "250 second")) shouldBe SmtpReply(OK, listOf("first", "second"))
            ReplyLines.parse(listOf("250")) shouldBe SmtpReply(OK, listOf(""))
        }

        test("refuses a malformed line") {
            shouldThrow<SmtpProtocolException> { ReplyLines.parse(listOf("hello")) }
        }

        test("refuses mixed codes") {
            shouldThrow<SmtpProtocolException> { ReplyLines.parse(listOf("250-first", "251 second")) }
        }
    }
})
