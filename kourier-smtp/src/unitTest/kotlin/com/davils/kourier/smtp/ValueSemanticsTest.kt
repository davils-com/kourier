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

import com.davils.kontinuity.core.CallRejectedException
import com.davils.kontinuity.core.InstanceName
import com.davils.kontinuity.core.ResilienceKind
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.smtp.message.MailAttachment
import com.davils.kourier.smtp.message.MailHeader
import com.davils.kourier.smtp.message.MailInline
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpFailureKind
import com.davils.kourier.smtp.outcome.SmtpRecipientRejection
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.smtp.protocol.SmtpReply
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.io.bytestring.ByteString

private const val SERVER: String = "mail.example.com:587"
private const val ID: String = "a@example.com"
private const val REASON: String = "reason"

private val rejection: CallRejectedException =
    object : CallRejectedException(InstanceName.of("smtp"), ResilienceKind.CircuitBreaker, "refused") {}

private fun reply(): SmtpReply = SmtpReply(code = 550, lines = listOf("5.1.1 unknown"))

private fun recipient(): SmtpRecipientRejection =
    SmtpRecipientRejection(recipient = MailAddress(address = ID), reply = reply())

private val samples: List<() -> Any> = listOf(
    { SmtpEvent.SessionOpened(SERVER) },
    { SmtpEvent.SessionFailed(SERVER, SmtpFailureKind.TimedOut) },
    { SmtpEvent.SessionClosed(SERVER) },
    { SmtpEvent.Delivered(server = SERVER, messageId = ID, recipients = 1, attempts = 1) },
    { SmtpEvent.Rejected(server = SERVER, messageId = ID, failure = SmtpFailureKind.SenderRejected) },
    { SmtpEvent.Failed(server = SERVER, messageId = ID, failure = SmtpFailureKind.TimedOut, attempts = 2) },
    { SmtpEvent.Refused(server = SERVER, messageId = ID) },
    { MailHeader(name = "X-Ticket", value = "42") },
    { MailAttachment(name = "a.pdf", content = ByteString(1, 2), type = ContentType.PDF) },
    { MailInline(contentId = "logo", content = ByteString(1, 2), type = ContentType.PNG) },
    { reply() },
    { recipient() },
    { SmtpSendResult.Delivered(messageId = ID, accepted = emptyList(), rejected = listOf(recipient()), attempts = 1) },
    { SmtpSendResult.Rejected(failure = SmtpFailure.TlsUnavailable, attempts = 1) },
    { SmtpSendResult.Failed(failure = SmtpFailure.TimedOut(REASON), attempts = 2) },
    { SmtpSendResult.Refused(rejection) },
    { SmtpFailure.ConnectionFailed(REASON) },
    { SmtpFailure.ConnectionLost(REASON) },
    { SmtpFailure.TimedOut(REASON) },
    { SmtpFailure.ServiceUnavailable(reply()) },
    { SmtpFailure.TlsFailed(TlsFailure.Untrusted) },
    { SmtpFailure.AuthenticationUnavailable(REASON) },
    { SmtpFailure.AuthenticationUnavailable(REASON, isTransient = true) },
    { SmtpFailure.AuthenticationFailed(reply()) },
    { SmtpFailure.SenderRejected(reply()) },
    { SmtpFailure.RecipientsRejected(listOf(recipient())) },
    { SmtpFailure.MessageRejected(reply()) },
    { SmtpFailure.MessageTooLarge(size = 2L, limit = 1L) },
    { SmtpFailure.ProtocolViolation(REASON) },
    { SmtpFailure.Ambiguous(REASON) },
)

class ValueSemanticsTest : FunSpec({
    context("every value") {
        test("equals an equal value, hashes alike, renders alike and differs from other types") {
            samples.forEach { sample ->
                val value = sample()
                val copy = sample()

                value shouldBe copy
                value.hashCode() shouldBe copy.hashCode()
                value.toString() shouldBe copy.toString()
                value.equals(REASON) shouldBe false
                value shouldNotBe Any()
            }
        }
    }

    context("objects") {
        test("render their names") {
            SmtpSendResult.Closed.toString() shouldBe "Closed"
            SmtpFailure.TlsUnavailable.toString() shouldBe "TlsUnavailable"
            SmtpFailure.InternationalUnsupported.toString() shouldBe "InternationalUnsupported"
        }
    }

    context("missing credentials") {
        test("differ by whether they may pass") {
            val lasting = SmtpFailure.AuthenticationUnavailable(REASON)

            lasting.isTransient shouldBe false
            lasting shouldNotBe SmtpFailure.AuthenticationUnavailable(REASON, isTransient = true)
        }
    }
})
