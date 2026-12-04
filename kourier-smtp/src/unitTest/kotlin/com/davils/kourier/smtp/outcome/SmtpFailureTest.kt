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

package com.davils.kourier.smtp.outcome

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.smtp.protocol.SmtpReply
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly

private const val BUSY: Int = 451
private const val UNKNOWN: Int = 550
private const val SIZE: Long = 20
private const val LIMIT: Long = 10
private val busy = SmtpReply(BUSY, listOf("busy"))
private val unknown = SmtpReply(UNKNOWN, listOf("unknown"))

private val failures: List<SmtpFailure> = listOf(
    SmtpFailure.ConnectionFailed("refused"),
    SmtpFailure.ConnectionLost("reset"),
    SmtpFailure.TimedOut("slow"),
    SmtpFailure.ServiceUnavailable(busy),
    SmtpFailure.TlsUnavailable,
    SmtpFailure.TlsFailed(TlsFailure.Untrusted),
    SmtpFailure.AuthenticationUnavailable("none"),
    SmtpFailure.AuthenticationFailed(unknown),
    SmtpFailure.SenderRejected(unknown),
    SmtpFailure.RecipientsRejected(listOf(SmtpRecipientRejection(MailAddress("a@example.com"), busy))),
    SmtpFailure.MessageRejected(busy),
    SmtpFailure.MessageTooLarge(size = SIZE, limit = LIMIT),
    SmtpFailure.InternationalUnsupported,
    SmtpFailure.ProtocolViolation("garbage"),
    SmtpFailure.Ambiguous("lost after the data"),
)

class SmtpFailureTest : FunSpec({
    context("every failure") {
        test("names its kind") {
            failures.map { failure -> failure.kind } shouldContainExactly SmtpFailureKind.entries
        }

        test("knows whether it may pass") {
            failures.map { failure -> failure.isTransient } shouldContainExactly listOf(
                true, true, true, true, false, false, false, false, false, true, true, false, false, false, false,
            )
        }
    }
})
