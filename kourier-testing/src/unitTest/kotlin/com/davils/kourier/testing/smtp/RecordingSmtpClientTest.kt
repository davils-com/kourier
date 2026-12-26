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

package com.davils.kourier.testing.smtp

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.HealthStatus
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.time.Duration.Companion.seconds

class RecordingSmtpClientTest : FunSpec({
    context("sending") {
        test("records every mail and delivers it to every recipient") {
            val client = RecordingSmtpClient()
            val mail = testMail { cc("lead@example.com") }

            val result = client.send(mail)

            client.mails.value shouldContainExactly listOf(mail)
            result shouldBe SmtpSendResult.Delivered(
                messageId = TestMails.MESSAGE_ID,
                accepted = listOf(MailAddress(TestMails.TO), MailAddress("lead@example.com")),
                rejected = emptyList(),
                attempts = 1,
            )
        }

        test("keeps the message id of the mail") {
            deliveredResultOf(testMail { messageId = "own@example.com" })
                .shouldBeInstanceOf<SmtpSendResult.Delivered>()
                .messageId shouldBe "own@example.com"
        }

        test("answers with the result it was given") {
            val rejected = SmtpSendResult.Rejected(SmtpFailure.TlsUnavailable, attempts = 1)

            RecordingSmtpClient { rejected }.send(testMail()) shouldBe rejected
        }
    }

    context("lifecycle") {
        test("connects while it is open") {
            val client = RecordingSmtpClient()

            client.connect() shouldBe Outcome.Success(Unit)
            client.drain(1.seconds)
            client.connect() shouldBe
                Outcome.Failure(SmtpFailure.ConnectionFailed("the client is draining or closed"))
        }

        test("drains, closes and reports its health") {
            val client = RecordingSmtpClient()

            client.check() shouldBe Health.Up
            client.drain(1.seconds) shouldBe true
            client.state.value shouldBe MailClientState.Draining
            client.check().status shouldBe HealthStatus.Degraded
            client.close()
            client.drain(1.seconds) shouldBe true
            client.check().status shouldBe HealthStatus.Down
            client.send(testMail()) shouldBe SmtpSendResult.Closed
            client.mails.value.shouldBeEmpty()
        }
    }

    context("test mails") {
        test("have sensible defaults") {
            val mail = testMail()

            mail.from shouldBe MailAddress(TestMails.FROM)
            mail.to shouldContainExactly listOf(MailAddress(TestMails.TO))
            mail.subject shouldBe TestMails.SUBJECT
            mail.text shouldBe TestMails.TEXT
        }
    }
})
