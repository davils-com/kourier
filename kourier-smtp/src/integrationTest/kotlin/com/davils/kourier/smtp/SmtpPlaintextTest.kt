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

class SmtpPlaintextTest : FunSpec({
    val mailpit = mailpit(MailpitMode.Plain)

    context("a server without tls").config(enabledIf = { isDockerAvailable }) {
        test("is refused when starttls is required") {
            val result = sending(mailpit.target(MailSecurity.StartTls)) { client -> client.send(testMail()) }

            result shouldBe SmtpSendResult.Rejected(SmtpFailure.TlsUnavailable, attempts = 1)
        }

        test("is used without credentials when plaintext was asked for") {
            val target = mailpit.target(MailSecurity.None, tls = null)

            val result = sending(target, configure = { credentials = null }) { client -> client.send(testMail()) }

            result.shouldBeInstanceOf<SmtpSendResult.Delivered>()
        }
    }
})
