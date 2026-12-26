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

import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.security.mailTls
import com.davils.kourier.smtp.fixture.MAILPIT_PASSWORD
import com.davils.kourier.smtp.fixture.MAILPIT_USER
import com.davils.kourier.smtp.fixture.MailpitMode
import com.davils.kourier.smtp.fixture.isDockerAvailable
import com.davils.kourier.smtp.fixture.mailpit
import com.davils.kourier.smtp.fixture.sending
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import com.davils.krypt.core.SecretText
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private val success: Outcome<Unit, SmtpFailure> = Outcome.Success(Unit)

private fun passwords(vararg secrets: String): CredentialsProvider {
    val pending = ArrayDeque(secrets.toList())
    return CredentialsProvider { MailCredentials.Password(MAILPIT_USER, SecretText.of(pending.removeFirst())) }
}

private fun failureOf(outcome: Outcome<Unit, SmtpFailure>): SmtpFailure =
    outcome.shouldBeInstanceOf<Outcome.Failure<SmtpFailure>>().failure

class SmtpRotationTest : FunSpec({
    val mailpit = mailpit(MailpitMode.StartTls)

    beforeTest { if (isDockerAvailable) mailpit.api.clear() }

    context("connecting").config(enabledIf = { isDockerAvailable }) {
        test("proves the connection and the credentials without a mail") {
            val target = mailpit.target(MailSecurity.StartTls, mailpit::pinned)

            sending(target) { client -> client.connect() } shouldBe success
            mailpit.api.messages().shouldBeEmpty()
        }

        test("reports a wrong password") {
            val outcome = sending(mailpit.target(MailSecurity.StartTls, mailpit::pinned), configure = {
                credentials = null
                credentialsProvider = passwords("wrong")
            }) { client -> client.connect() }

            failureOf(outcome).shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>()
        }
    }

    context("a rotated password").config(enabledIf = { isDockerAvailable }) {
        test("is used by the next session of the same client") {
            val results = sending(mailpit.target(MailSecurity.StartTls, mailpit::pinned), configure = {
                credentials = null
                credentialsProvider = passwords("outdated", MAILPIT_PASSWORD)
            }) { client -> List(2) { client.send(testMail()) } }

            val rejected = results.first().shouldBeInstanceOf<SmtpSendResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>()
            results.last().shouldBeInstanceOf<SmtpSendResult.Delivered>()
        }

        test("that cannot be fetched at first is waited for") {
            val source = passwords(MAILPIT_PASSWORD)
            val outages = ArrayDeque(listOf("the vault is sealed"))

            val result = sending(mailpit.target(MailSecurity.StartTls, mailpit::pinned), configure = {
                credentials = null
                credentialsProvider = CredentialsProvider {
                    outages.removeFirstOrNull()?.let { outage -> error(outage) }
                    source.credentials()
                }
            }) { client -> client.send(testMail()) }

            result.shouldBeInstanceOf<SmtpSendResult.Delivered>()
        }
    }

    context("a rotated trust").config(enabledIf = { isDockerAvailable }) {
        test("is used by the next session of the same client") {
            val tls = mailTls(Crypto())
            val target = mailpit.target(MailSecurity.StartTls) { _ -> tls }
            val trusted = mailpit.trusted(target.pki).configuration
            val anchors = trusted.trust.anchors

            val outcomes = sending(target) { client ->
                val refused = client.connect()
                tls.rotate(anchors = anchors)
                listOf(refused, client.connect())
            }

            failureOf(outcomes.first()).shouldBeInstanceOf<SmtpFailure.TlsFailed>()
            outcomes.last() shouldBe success
        }
    }
})
