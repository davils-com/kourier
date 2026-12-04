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
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class SmtpImplicitTlsTest : FunSpec({
    val mailpit = mailpit(MailpitMode.Implicit)

    context("delivering over implicit tls").config(enabledIf = { isDockerAvailable }) {
        test("secures the connection before the greeting") {
            val target = mailpit.target(MailSecurity.Implicit, mailpit::trusted)

            val result = sending(target) { client -> client.send(testMail()) }

            result.shouldBeInstanceOf<SmtpSendResult.Delivered>()
            mailpit.api.messages().size shouldBe 1
        }
    }
})
