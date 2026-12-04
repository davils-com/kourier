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

package com.davils.kourier.imap.session

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.core.transport.TlsException
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.ImapClosedException
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.ImapResponse
import com.davils.kourier.imap.protocol.ImapResponseCode
import com.davils.kourier.imap.protocol.ImapStatus
import com.davils.kourier.imap.protocol.ImapTooLargeException
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.IOException
import java.net.SocketTimeoutException

private const val SIZE: Long = 2L

private val untrusted = TlsFailure.Untrusted
private const val LIMIT: Long = 1L

private const val NONEXISTENT: String = "NONEXISTENT"

private val mailbox: ImapMailboxName = ImapMailboxName("Archive")

private fun refusal(code: String?): ImapResponse =
    ImapResponse(ImapStatus.No, code?.let { name -> ImapResponseCode(name, null) }, "no")

@OptIn(DavilsInternal::class)
class SessionHelpersTest : FunSpec({
    context("rejections") {
        test("name a mailbox that does not exist or already exists") {
            Rejections.of(refusal(NONEXISTENT), mailbox) shouldBe ImapFailure.MailboxNotFound(mailbox)
            Rejections.of(refusal("TRYCREATE"), mailbox) shouldBe ImapFailure.MailboxNotFound(mailbox)
            Rejections.of(refusal("ALREADYEXISTS"), mailbox) shouldBe ImapFailure.MailboxExists(mailbox)
        }

        test("keep the response otherwise") {
            Rejections.of(refusal(NONEXISTENT)) shouldBe ImapFailure.CommandRejected(refusal(NONEXISTENT))
            Rejections.of(refusal("ALERT"), mailbox) shouldBe ImapFailure.CommandRejected(refusal("ALERT"))
            Rejections.of(refusal(null), mailbox) shouldBe ImapFailure.CommandRejected(refusal(null))
        }
    }

    context("failures") {
        test("are classified by their cause") {
            Failures.connecting(IOException("refused")) shouldBe ImapFailure.ConnectionFailed("refused")
            Failures.during(
                ImapClosedException(),
            ) shouldBe ImapFailure.ConnectionLost("The server closed the connection")
            Failures.during(ImapProtocolException("bad")) shouldBe ImapFailure.ProtocolViolation("bad")
            Failures.during(TlsException(untrusted)) shouldBe ImapFailure.TlsFailed(untrusted)
            Failures.during(SocketTimeoutException("slow")) shouldBe ImapFailure.TimedOut("slow")
            Failures.during(
                ImapTooLargeException(size = SIZE, limit = LIMIT),
            ) shouldBe ImapFailure.MessageTooLarge(size = SIZE, limit = LIMIT)
            Failures.reasonOf(IOException()) shouldBe "IOException"
        }
    }
})
