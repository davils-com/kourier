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

package com.davils.kourier.smtp

import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.smtp.fixture.MailpitMode
import com.davils.kourier.smtp.fixture.isDockerAvailable
import com.davils.kourier.smtp.fixture.mailpit
import com.davils.kourier.smtp.fixture.sending
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val ATTEMPTS: Int = 4

class SmtpChaosTest : FunSpec({
    val busy = mailpit(MailpitMode.Plain, chaos = "Recipient:451:100")

    val unknown = mailpit(MailpitMode.Plain, chaos = "Recipient:550:100")

    context("a server that refuses recipients").config(enabledIf = { isDockerAvailable }) {
        test("is asked again while it refuses for now and then given up on") {
            val target = busy.target(MailSecurity.None, tls = null)

            val result = sending(target, configure = { credentials = null }) { client -> client.send(testMail()) }

            val failed = result.shouldBeInstanceOf<SmtpSendResult.Failed>()
            failed.failure.shouldBeInstanceOf<SmtpFailure.RecipientsRejected>()
            failed.attempts shouldBe ATTEMPTS
        }

        test("is not asked again when it refuses for good") {
            val target = unknown.target(MailSecurity.None, tls = null)

            val result = sending(target, configure = { credentials = null }) { client -> client.send(testMail()) }

            val rejected = result.shouldBeInstanceOf<SmtpSendResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<SmtpFailure.RecipientsRejected>()
            rejected.attempts shouldBe 1
        }
    }
})
