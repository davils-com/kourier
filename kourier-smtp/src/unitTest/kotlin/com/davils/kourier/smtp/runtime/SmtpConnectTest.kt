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

package com.davils.kourier.smtp.runtime

import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.smtp.SmtpMetricNames
import com.davils.kourier.smtp.fixture.BareClient
import com.davils.kourier.smtp.fixture.ClientSetup
import com.davils.kourier.smtp.fixture.counted
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val TWO: Int = 2
private const val OUTCOME: String = "outcome"
private const val REFUSED: String = "refused"
private const val NOOP: String = "NOOP"
private val success: Outcome<Unit, SmtpFailure> = Outcome.Success(Unit)

private fun failureOf(outcome: Outcome<Unit, SmtpFailure>): SmtpFailure =
    outcome.shouldBeInstanceOf<Outcome.Failure<SmtpFailure>>().failure

class SmtpConnectTest : FunSpec({
    context("connecting").config(coroutineTestScope = true) {
        test("secures, authenticates and checks a session without sending a mail") {
            val setup = ClientSetup(this)

            setup.client.connect() shouldBe success

            setup.server.commands.map { command -> command.substringBefore(' ') } shouldContainExactly
                listOf("EHLO", "STARTTLS", "EHLO", "AUTH", NOOP)
            setup.registry.counted(SmtpMetricNames.SESSIONS, OUTCOME to "opened") shouldBe 1L
            setup.server.messages.size shouldBe 0
        }

        test("leaves its session to the next mail") {
            val setup = ClientSetup(this)

            setup.client.connect() shouldBe success
            setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Delivered>()

            setup.server.connections shouldBe 1
        }

        test("opens a session of its own and closes it while another one waits") {
            val setup = ClientSetup(this)
            setup.client.send(testMail())

            repeat(times = 2) { setup.client.connect() shouldBe success }

            setup.server.connections shouldBe TWO + 1
            setup.quits() shouldBe TWO
        }

        test("takes the place of an idle session when the pool is full") {
            val setup = ClientSetup(this) { pool { maxSessions = 1 } }
            setup.client.send(testMail())

            setup.client.connect() shouldBe success

            setup.server.commands.filter { command -> command == "QUIT" || command == NOOP } shouldContainExactly
                listOf("QUIT", NOOP)
            setup.client.send(testMail())
            setup.server.connections shouldBe TWO
        }

        test("waits for a session while every one delivers") {
            val setup = ClientSetup(this, opening = { open ->
                delay(1.minutes)
                open()
            }) { pool { maxSessions = 1 } }
            val sending = backgroundScope.async { setup.client.send(testMail()) }
            testScheduler.runCurrent()

            setup.client.connect() shouldBe success

            sending.await().shouldBeInstanceOf<SmtpSendResult.Delivered>()
            setup.server.connections shouldBe TWO
        }
    }

    context("a server that cannot be used").config(coroutineTestScope = true) {
        test("is reported after one attempt and keeps the sessions that work") {
            val setup = ClientSetup(this)
            setup.client.send(testMail())
            setup.server.reply("AUTH", "535 5.7.8 bad credentials")

            failureOf(setup.client.connect()).shouldBeInstanceOf<SmtpFailure.AuthenticationFailed>()

            setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Delivered>()
            setup.server.connections shouldBe TWO
        }

        test("is reported when it does not answer the check") {
            val setup = ClientSetup(this)
            setup.server.reply(NOOP, "421 4.3.2 shutting down")

            failureOf(setup.client.connect()).shouldBeInstanceOf<SmtpFailure.ServiceUnavailable>()
            setup.server.failures[NOOP] = IOException("reset")
            failureOf(setup.client.connect()) shouldBe SmtpFailure.ConnectionLost("reset")

            setup.server.closings shouldBe TWO
        }

        test("is reported when the attempt takes too long") {
            val setup = ClientSetup(this, opening = { open ->
                delay(1.minutes)
                open()
            }) { timeouts { attempt = 10.seconds } }

            failureOf(setup.client.connect()) shouldBe SmtpFailure.TimedOut("The attempt exceeded 10s")
        }

        test("is not counted by the circuit breaker and not hidden by it") {
            val setup = ClientSetup(this)
            setup.server.connectFailure = IOException(REFUSED)
            repeat(times = 3) { setup.client.send(testMail()) }

            failureOf(setup.client.connect()) shouldBe SmtpFailure.ConnectionFailed(REFUSED)
            setup.server.connectFailure = null
            setup.client.connect() shouldBe success

            setup.client.send(testMail()).shouldBeInstanceOf<SmtpSendResult.Refused>()
        }
    }

    context("the end of the client").config(coroutineTestScope = true) {
        test("refuses to connect once it drains") {
            val setup = ClientSetup(this)
            setup.client.drain(1.seconds)

            failureOf(setup.client.connect()) shouldBe
                SmtpFailure.ConnectionFailed("the client is draining or closed")
            setup.server.connections shouldBe 0
        }

        test("abandons the session when the check is cancelled") {
            val setup = ClientSetup(this)
            setup.server.failures[NOOP] = CancellationException("cancelled")

            shouldThrow<CancellationException> { setup.client.connect() }

            setup.server.closings shouldBe 1
            setup.quits() shouldBe 0
            setup.client.drain(1.seconds) shouldBe true
        }
    }

    context("an implementation of an application") {
        test("fails until it says how to connect") {
            failureOf(BareClient.connect()) shouldBe
                SmtpFailure.ConnectionFailed("the client cannot prove its connection")
        }
    }
})
