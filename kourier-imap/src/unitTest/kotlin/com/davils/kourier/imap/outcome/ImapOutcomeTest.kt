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

package com.davils.kourier.imap.outcome

import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.imap.fixture.rejection
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.protocol.ImapResponse
import com.davils.kourier.imap.protocol.ImapResponseCode
import com.davils.kourier.imap.protocol.ImapStatus
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val SIZE: Long = 2L
private const val LIMIT: Long = 1L
private const val WATCHES: Int = 3

private val busy: ImapResponse = ImapResponse(ImapStatus.No, ImapResponseCode("INUSE", null), "busy")
private val refused: ImapResponse = ImapResponse(ImapStatus.No, null, "no")
private val mailbox: ImapMailboxName = ImapMailboxName.INBOX

private val transient: List<ImapFailure> = listOf(
    ImapFailure.ConnectionFailed("x"),
    ImapFailure.ConnectionLost("x"),
    ImapFailure.TimedOut("x"),
    ImapFailure.ServiceUnavailable(refused),
    ImapFailure.AuthenticationFailed(busy),
    ImapFailure.CommandRejected(busy),
)

private val permanent: List<ImapFailure> = listOf(
    ImapFailure.TlsUnavailable,
    ImapFailure.TlsFailed(TlsFailure.Untrusted),
    ImapFailure.AuthenticationUnavailable("x"),
    ImapFailure.AuthenticationFailed(refused),
    ImapFailure.CommandRejected(refused),
    ImapFailure.MailboxNotFound(mailbox),
    ImapFailure.MailboxExists(mailbox),
    ImapFailure.UidValidityChanged(expected = ImapUidValidity(LIMIT), actual = ImapUidValidity(SIZE)),
    ImapFailure.ExtensionUnavailable("MOVE"),
    ImapFailure.TooManyWatches(WATCHES),
    ImapFailure.MessageTooLarge(size = SIZE, limit = LIMIT),
    ImapFailure.ProtocolViolation("x"),
    ImapFailure.Ambiguous("x"),
)

class ImapOutcomeTest : FunSpec({
    context("failures") {
        test("are transient while the server or the network may recover") {
            transient.all { failure -> failure.isTransient } shouldBe true
            permanent.none { failure -> failure.isTransient } shouldBe true
        }

        test("name a kind of their own") {
            (transient + permanent).map { failure -> failure.kind.name }.toSet() shouldBe
                ImapFailureKind.entries.map { kind -> kind.name }.toSet()
        }
    }

    context("results") {
        test("hand out a value only on success") {
            ImapResult.Success(1, attempts = 1).valueOrNull shouldBe 1
            ImapResult.Rejected(ImapFailure.TlsUnavailable, attempts = 1).valueOrNull.shouldBeNull()
            ImapResult.Failed(ImapFailure.TimedOut("x"), attempts = 2).valueOrNull.shouldBeNull()
            ImapResult.Refused(rejection()).valueOrNull.shouldBeNull()
            ImapResult.Closed.valueOrNull.shouldBeNull()
        }
    }
})
