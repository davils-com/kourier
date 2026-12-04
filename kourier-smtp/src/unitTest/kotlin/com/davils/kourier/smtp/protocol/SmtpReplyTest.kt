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
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val OK: Int = 250
private const val INTERMEDIATE: Int = 354
private const val BUSY: Int = 451
private const val UNKNOWN_USER: Int = 550
private const val INFORMATION: Int = 100
private const val BEYOND: Int = 600

class SmtpReplyTest : FunSpec({
    context("classes") {
        test("a completion is a success") {
            val reply = SmtpReply(OK, listOf("ok"))

            reply.isSuccess shouldBe true
            reply.isTransient shouldBe false
            reply.isPermanent shouldBe false
        }

        test("an intermediate reply is neither success nor failure") {
            val reply = SmtpReply(INTERMEDIATE, listOf("go"))

            reply.isSuccess shouldBe false
            reply.isTransient shouldBe false
            reply.isPermanent shouldBe false
        }

        test("a code beyond the classes is none of them") {
            SmtpReply(INFORMATION, listOf("x")).isSuccess shouldBe false
            SmtpReply(BEYOND, listOf("x")).isPermanent shouldBe false
        }

        test("a 4xx reply is transient and a 5xx reply permanent") {
            SmtpReply(BUSY, listOf("busy")).isTransient shouldBe true
            SmtpReply(UNKNOWN_USER, listOf("unknown")).isPermanent shouldBe true
        }
    }

    context("text") {
        test("joins the lines and reads the enhanced status code") {
            val reply = SmtpReply(UNKNOWN_USER, listOf("5.1.1 unknown user", "try again"))

            reply.text shouldBe "5.1.1 unknown user try again"
            reply.enhancedStatus shouldBe "5.1.1"
            reply.toString() shouldBe "550 5.1.1 unknown user try again"
        }

        test("has no enhanced status code without one") {
            SmtpReply(OK, listOf("ok")).enhancedStatus.shouldBeNull()
            SmtpReply(OK, emptyList()).enhancedStatus.shouldBeNull()
        }
    }
})
