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

@file:OptIn(DavilsInternal::class)

package com.davils.kourier.smtp.protocol

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.smtp.fixture.FakeSmtpServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.seconds

private const val READY: Int = 220
private const val OK: Int = 250
private const val TOO_MANY: Int = 200

private suspend fun conversationWith(server: FakeSmtpServer): SmtpConversation =
    SmtpConversation(server.connect(), commandTimeout = 1.seconds)

class SmtpConversationTest : FunSpec({
    context("replies") {
        test("reads the greeting and a multi line reply") {
            val server = FakeSmtpServer()
            val conversation = conversationWith(server)

            conversation.reply().code shouldBe READY
            val hello = conversation.command("EHLO kourier")

            hello.code shouldBe OK
            hello.lines.first() shouldBe "fake.example"
            server.commands shouldBe listOf("EHLO kourier")
        }

        test("fails when the server closes the connection") {
            val server = FakeSmtpServer()
            val conversation = conversationWith(server)
            conversation.reply()

            shouldThrow<SmtpProtocolException> { conversation.reply() }
        }

        test("fails when a reply never ends") {
            val server = FakeSmtpServer()
            server.reply("NOOP", List(TOO_MANY) { "250 more" }.joinToString("\n"))
            val conversation = conversationWith(server)
            conversation.reply()

            shouldThrow<SmtpProtocolException> { conversation.command("NOOP") }
        }
    }

    context("the connection") {
        test("is upgraded, written to raw and closed through the conversation") {
            val server = FakeSmtpServer()
            val conversation = conversationWith(server)

            conversation.isSecure shouldBe false
            conversation.upgradeToTls()
            conversation.isSecure shouldBe true
            conversation.write("RSET\r\n".encodeToByteArray())
            conversation.close()

            server.commands shouldBe listOf("RSET")
            server.closings shouldBe 1
        }
    }
})
