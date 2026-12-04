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

import com.davils.kontinuity.policy.resilience
import com.davils.kontinuity.timelimiter.timeLimiter
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.smtp.builder.SmtpServerBuilder
import com.davils.kourier.smtp.fixture.TLS
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.matchers.shouldBe

private const val HOST: String = "mail.example.com"

private fun SmtpServerBuilder.secured() {
    host = HOST
    tls = TLS
}

class SmtpClientsTest : FunSpec({
    context("the entry point").config(coroutineTestScope = true) {
        test("builds an open client without connecting") {
            val client = smtpClient(backgroundScope) { server { secured() } }

            client.state.value shouldBe MailClientState.Open
            client.close()
        }

        test("uses the resilience it was given") {
            val given = resilience("given") { timeLimiter(timeLimiter("given")) }
            val client = smtpClient(backgroundScope) {
                server { secured() }
                resilience = given
            }

            client.toString() shouldBe "SmtpClient(smtp, SmtpServer(mail.example.com:587, security=StartTls, " +
                "tls=configured, heloName=localhost), Open)"
            client.close()
        }

        test("refuses an invalid configuration") {
            shouldThrow<ValidationException> { smtpClient(backgroundScope) { } }
        }
    }
})
