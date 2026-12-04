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

import com.davils.kollect.core.meterRegistry
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.security.mailTls
import com.davils.kourier.smtp.fixture.MAILPIT_USER
import com.davils.kourier.smtp.fixture.MailpitMode
import com.davils.kourier.smtp.fixture.counted
import com.davils.kourier.smtp.fixture.isDockerAvailable
import com.davils.kourier.smtp.fixture.mailpit
import com.davils.kourier.smtp.fixture.sending
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.message.mail
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import com.davils.krypt.core.SecretText
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.x509.path.PinSet
import io.kotest.core.spec.style.FunSpec
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.longs.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.io.bytestring.ByteString
import kotlin.io.encoding.Base64

private const val MAILS: Int = 20
private const val SESSIONS: Int = 3
private const val PIN_BYTES: Int = 32
private const val SUBJECT: String = "Rack R12 – Störung an Port Gi0/1"
private const val BLIND_COPY: String = "audit@example.com"
private val pdf: ByteString = ByteString("%PDF-1.7 kourier".encodeToByteArray())
private val png: ByteString = ByteString(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))

private fun incident(): Mail = mail {
    from(address = "kourier@example.com", name = "kourier Monitoring")
    to(address = "ops@example.com", name = "Ops Team")
    cc("lead@example.com")
    bcc(BLIND_COPY)
    subject = SUBJECT
    text = "Port Gi0/1 ist seit 08:30 down.\n.\nEnde"
    html = "<p>Port <b>Gi0/1</b> ist down.</p><img src=\"cid:logo\">"
    attach("Bericht März.pdf", pdf, ContentType.PDF)
    inline("logo", png, ContentType.PNG)
    header(name = "X-Rack", value = "R12")
}

class SmtpStartTlsTest : FunSpec({
    val mailpit = mailpit(MailpitMode.StartTls)

    beforeTest { if (isDockerAvailable) mailpit.api.clear() }

    context("delivering over starttls").config(enabledIf = { isDockerAvailable }) {
        test("hands a complete mail to the server") {
            val target = mailpit.target(MailSecurity.StartTls, mailpit::pinned)

            val result = sending(target) { client -> client.send(incident()) }

            val delivered = result.shouldBeInstanceOf<SmtpSendResult.Delivered>()
            val stored = mailpit.api.messages().single()
            val raw = mailpit.api.raw(stored.id)
            stored.messageId shouldBe delivered.messageId
            stored.subject shouldBe SUBJECT
            stored.to shouldContainExactly listOf("ops@example.com")
            stored.bcc shouldContainExactly listOf(BLIND_COPY)
            stored.attachments shouldBe 1
            raw.substringAfter("\r\nDate: ") shouldNotContain BLIND_COPY
            raw shouldContain "X-Rack: R12"
            raw shouldContain Base64.encode(pdf.toByteArray())
            raw shouldContain "Port Gi0/1 ist seit 08:30 down.\r\n.\r\nEnde"
        }

        test("trusts the certificate of the server from pem") {
            val target = mailpit.target(MailSecurity.StartTls, mailpit::trusted)

            sending(target) { client -> client.send(testMail()) }.shouldBeInstanceOf<SmtpSendResult.Delivered>()
        }

        test("reuses a few sessions for many mails") {
            val registry = meterRegistry()
            val target = mailpit.target(MailSecurity.StartTls, mailpit::pinned)

            val results = sending(target, configure = {
                pool { maxSessions = SESSIONS }
                meters = registry
            }) { client ->
                coroutineScope {
                    List(MAILS) { index -> async { client.send(testMail { subject = "mail $index" }) } }.awaitAll()
                }
            }

            results.forAll { result -> result.shouldBeInstanceOf<SmtpSendResult.Delivered>() }
            mailpit.api.messages().size shouldBe MAILS
            registry.counted(SmtpMetricNames.SESSIONS, "outcome" to "opened") shouldBeLessThanOrEqual SESSIONS.toLong()
        }
    }

    context("refusing over starttls").config(enabledIf = { isDockerAvailable }) {
        test("reports a wrong password without repeating it") {
            val target = mailpit.target(MailSecurity.StartTls, mailpit::pinned)
            val wrong = MailCredentials.Password(MAILPIT_USER, SecretText.of("wrong"))

            val result = sending(target, configure = { credentials = wrong }) { client -> client.send(testMail()) }

            val rejected = result.shouldBeInstanceOf<SmtpSendResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>()
            rejected.attempts shouldBe 1
        }

        test("refuses a server whose certificate is not pinned") {
            val stranger = PinSet(setOf(ByteString(ByteArray(PIN_BYTES))))
            val target = mailpit.target(MailSecurity.StartTls) { pki -> pki.client { pins = stranger } }

            val result = sending(target) { client -> client.send(testMail()) }

            val rejected = result.shouldBeInstanceOf<SmtpSendResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<SmtpFailure.TlsFailed>()
        }

        test("refuses a server whose certificate is not trusted by the system") {
            val target = mailpit.target(MailSecurity.StartTls) { _ -> mailTls(Crypto()) }

            val result = sending(target) { client -> client.send(testMail()) }

            val rejected = result.shouldBeInstanceOf<SmtpSendResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<SmtpFailure.TlsFailed>()
        }
    }
})
