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

import com.davils.kourier.imap.fixture.parsed
import com.davils.kourier.imap.fixture.resultOf
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.ImapTooLargeException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.IOException

private const val VALIDITY: Long = 1L
private const val RESET: String = "reset"

private fun accepted(line: String): Greeting.Accepted = Greetings.of(parsed(line)) as Greeting.Accepted

class GreetingsTest : FunSpec({
    context("greetings") {
        test("accept a server with or without capabilities") {
            val (capabilities, isPreAuthenticated) = accepted("* OK [CAPABILITY IMAP4rev1 STARTTLS] ready")
            val bare = accepted("* OK ready")

            capabilities?.isStartTlsOffered shouldBe true
            isPreAuthenticated shouldBe false
            bare.capabilities.shouldBeNull()
        }

        test("know a server that authenticated the connection already") {
            accepted("* PREAUTH welcome").isPreAuthenticated shouldBe true
        }

        test("refuse a server that says goodbye") {
            val refused = Greetings.of(parsed("* BYE overloaded")).shouldBeInstanceOf<Greeting.Refused>()

            refused.failure.shouldBeInstanceOf<ImapFailure.ServiceUnavailable>()
        }

        test("refuse anything but a status") {
            shouldThrow<ImapProtocolException> { Greetings.of(parsed("* 1 EXISTS")) }
        }
    }

    context("selections") {
        test("carry the uid validity of the selected mailbox") {
            val result = resultOf("* OK [UIDVALIDITY x] bad", "* OK [UIDVALIDITY 1] ok")

            Selections.of(ImapMailboxName.INBOX, result).uidValidity.value shouldBe VALIDITY
            shouldThrow<ImapProtocolException> {
                Selections.of(
                    ImapMailboxName.INBOX,
                    resultOf("* OK [UIDNEXT 2] x"),
                )
            }
        }
    }

    context("operation failures") {
        test("are ambiguous once a change was sent") {
            val lost = Failures.ofOperation(IOException(RESET), isMutationPending = false)
            val ambiguous = Failures.ofOperation(IOException(RESET), isMutationPending = true)
            val large = Failures.ofOperation(
                ImapTooLargeException(size = VALIDITY + 1, limit = VALIDITY),
                isMutationPending = true,
            )

            lost shouldBe ImapFailure.ConnectionLost(RESET)
            ambiguous.shouldBeInstanceOf<ImapFailure.Ambiguous>()
            large.shouldBeInstanceOf<ImapFailure.MessageTooLarge>()
        }
    }
})
