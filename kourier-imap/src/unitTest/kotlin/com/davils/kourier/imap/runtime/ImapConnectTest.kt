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

package com.davils.kourier.imap.runtime

import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.imap.fixture.BareClient
import com.davils.kourier.imap.fixture.ClientSetup
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val TWO: Int = 2
private const val REFUSED: String = "refused"
private const val NOOP: String = "NOOP"
private const val LOGOUT: String = "LOGOUT"
private const val AUTHENTICATE: String = "AUTHENTICATE"
private val success: Outcome<Unit, ImapFailure> = Outcome.Success(Unit)

private fun failureOf(outcome: Outcome<Unit, ImapFailure>): ImapFailure =
    outcome.shouldBeInstanceOf<Outcome.Failure<ImapFailure>>().failure

class ImapConnectTest : FunSpec({
    context("connecting").config(coroutineTestScope = true) {
        test("authenticates and checks a session and leaves it to the next operation") {
            val setup = ClientSetup(this)

            setup.client.connect() shouldBe success
            setup.client.mailboxes().shouldBeInstanceOf<ImapResult.Success<*>>()

            setup.server.commands.map { command -> command.substringBefore(' ') } shouldContainExactly
                listOf(AUTHENTICATE, NOOP, "LIST")
            setup.server.connections shouldBe 1
        }

        test("opens a session of its own and closes it while another one waits") {
            val setup = ClientSetup(this)
            setup.client.mailboxes()

            repeat(times = 2) { setup.client.connect() shouldBe success }

            setup.server.connections shouldBe TWO + 1
            setup.server.commands.count { command -> command == LOGOUT } shouldBe TWO
        }

        test("takes the place of an idle session when the pool is full") {
            val setup = ClientSetup(this) { pool { maxSessions = 1 } }
            setup.client.mailboxes()

            setup.client.connect() shouldBe success

            setup.server.commands.filter { command -> command == LOGOUT || command == NOOP } shouldContainExactly
                listOf(LOGOUT, NOOP)
        }
    }

    context("a server that cannot be used").config(coroutineTestScope = true) {
        test("is reported after one attempt and keeps the sessions that work") {
            val setup = ClientSetup(this)
            setup.client.mailboxes()
            setup.server.complete(verb = AUTHENTICATE, completion = "NO [AUTHENTICATIONFAILED] wrong")

            failureOf(setup.client.connect()).shouldBeInstanceOf<ImapFailure.AuthenticationFailed>()

            setup.client.mailboxes().shouldBeInstanceOf<ImapResult.Success<*>>()
            setup.server.connections shouldBe TWO
        }

        test("is reported when it does not answer the check") {
            val setup = ClientSetup(this)
            setup.server.complete(verb = NOOP, completion = "BAD not now")
            failureOf(setup.client.connect()).shouldBeInstanceOf<ImapFailure.ServiceUnavailable>()

            setup.server.untagged[NOOP] = "* BYE shutting down"
            failureOf(setup.client.connect()).shouldBeInstanceOf<ImapFailure.ServiceUnavailable>()

            setup.server.failures[NOOP] = IOException("reset")
            failureOf(setup.client.connect()) shouldBe ImapFailure.ConnectionLost("reset")
        }

        test("is reported when the attempt takes too long") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { awaitCancellation() }
                timeouts {
                    attempt = 10.seconds
                    credentials = 1.minutes
                }
            }

            failureOf(setup.client.connect()) shouldBe ImapFailure.TimedOut("The attempt exceeded 10s")
            setup.server.closings shouldBe 1
        }

        test("is not hidden by the circuit breaker") {
            val setup = ClientSetup(this)
            setup.server.connectFailure = IOException(REFUSED)
            repeat(times = 3) { setup.client.mailboxes() }

            failureOf(setup.client.connect()) shouldBe ImapFailure.ConnectionFailed(REFUSED)
            setup.server.connectFailure = null
            setup.client.connect() shouldBe success

            setup.client.mailboxes().shouldBeInstanceOf<ImapResult.Refused>()
        }
    }

    context("the end of the client").config(coroutineTestScope = true) {
        test("refuses to connect once it is closed") {
            val setup = ClientSetup(this)
            setup.client.close()

            failureOf(setup.client.connect()) shouldBe
                ImapFailure.ConnectionFailed("the client is draining or closed")
        }

        test("abandons the session when the check is cancelled") {
            val setup = ClientSetup(this)
            setup.server.failures[NOOP] = CancellationException("cancelled")

            shouldThrow<CancellationException> { setup.client.connect() }

            setup.server.closings shouldBe 1
            setup.client.drain(1.seconds) shouldBe true
        }
    }

    context("an implementation of an application") {
        test("fails until it says how to connect") {
            failureOf(BareClient.connect()) shouldBe
                ImapFailure.ConnectionFailed("the client cannot prove its connection")
        }
    }
})
