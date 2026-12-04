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

package com.davils.kourier.smtp.pool

import com.davils.kourier.smtp.fixture.rendered
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.pool.fixture.PoolSetup
import com.davils.kourier.smtp.session.DeliveryOutcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val TWO: Int = 2
private const val OPENED: String = "opened"
private const val CLOSED: String = "closed"

class SessionPoolTest : FunSpec({
    context("reuse") {
        test("delivers the next message over the same session") {
            val setup = PoolSetup()

            setup.pool.deliver(rendered()).shouldBeInstanceOf<DeliveryOutcome.Delivered>()
            setup.pool.deliver(rendered()).shouldBeInstanceOf<DeliveryOutcome.Delivered>()

            setup.server.connections shouldBe 1
            setup.pool.idleSessions shouldBe 1
            setup.pool.activeSessions shouldBe 0
            setup.listener.events shouldContainExactly listOf(OPENED)
        }

        test("opens a new session after the messages a session may carry") {
            val setup = PoolSetup { maxMessagesPerSession = 1 }

            setup.pool.deliver(rendered())
            setup.pool.deliver(rendered())

            setup.server.connections shouldBe TWO
            setup.listener.events shouldContainExactly listOf(OPENED, CLOSED, OPENED, CLOSED)
        }

        test("probes a session that waited and replaces it when it is gone") {
            val setup = PoolSetup { validateAfter = 1.seconds }
            setup.pool.deliver(rendered())
            setup.time += 2.seconds
            setup.server.failures["NOOP"] = IOException("gone")

            setup.pool.deliver(rendered()).shouldBeInstanceOf<DeliveryOutcome.Delivered>()

            setup.server.connections shouldBe TWO
        }

        test("keeps a session that answers the probe") {
            val setup = PoolSetup { validateAfter = 1.seconds }
            setup.pool.deliver(rendered())
            setup.time += 2.seconds

            setup.pool.deliver(rendered())

            setup.server.connections shouldBe 1
            setup.server.commands.count { command -> command == "NOOP" } shouldBe 1
        }

        test("replaces a session that outlived its lifetime") {
            val setup = PoolSetup { maxLifetime = 1.minutes }
            setup.pool.deliver(rendered())
            setup.time += 2.minutes

            setup.pool.deliver(rendered())

            setup.server.connections shouldBe TWO
            setup.quits() shouldBe 1
        }
    }

    context("failures") {
        test("reports a session that could not be opened") {
            val setup = PoolSetup()
            setup.server.connectFailure = IOException("refused")

            setup.pool.deliver(rendered()) shouldBe
                DeliveryOutcome.Failed(SmtpFailure.ConnectionFailed("refused"), isSessionUsable = false)
            setup.listener.events shouldContainExactly listOf("failed ConnectionFailed")
        }

        test("discards a session that broke") {
            val setup = PoolSetup()
            setup.server.writeFailures["BODY"] = IOException("broken pipe")

            setup.pool.deliver(rendered()).isSessionUsable shouldBe false

            setup.pool.idleSessions shouldBe 0
            setup.listener.events shouldContainExactly listOf(OPENED, CLOSED)
        }

        test("abandons a session when delivering is cancelled") {
            val setup = PoolSetup()
            setup.server.writeFailures["BODY"] = CancellationException("cancelled")

            shouldThrow<CancellationException> { setup.pool.deliver(rendered()) }

            setup.pool.activeSessions shouldBe 0
            setup.quits() shouldBe 0
            setup.listener.events shouldContainExactly listOf(OPENED, CLOSED)
        }
    }

    context("housekeeping") {
        test("evicts sessions that waited too long") {
            val setup = PoolSetup { idleTimeout = 10.seconds }
            setup.pool.deliver(rendered())

            setup.pool.evictIdle()
            setup.pool.idleSessions shouldBe 1
            setup.time += 10.seconds
            setup.pool.evictIdle()

            setup.pool.idleSessions shouldBe 0
            setup.quits() shouldBe 1
        }

        test("evicts sessions that outlived their lifetime while waiting") {
            val setup = PoolSetup {
                maxLifetime = 5.seconds
                idleTimeout = 1.minutes
            }
            setup.pool.deliver(rendered())
            setup.time += 6.seconds

            setup.pool.evictIdle()

            setup.pool.idleSessions shouldBe 0
        }

        test("closes every waiting session and every session released afterwards") {
            val setup = PoolSetup()
            setup.pool.deliver(rendered())

            setup.pool.close()
            setup.pool.deliver(rendered())

            setup.pool.idleSessions shouldBe 0
            setup.quits() shouldBe TWO
        }
    }
})
