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

package com.davils.kourier.core.shutdown

import com.davils.knot.shutdown.ShutdownPhase
import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.knot.shutdown.shutdown
import com.davils.knot.shutdown.task.ShutdownTaskName
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.testing.smtp.RecordingSmtpClient
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.coroutineScope

class MailClientShutdownsTest : FunSpec({
    context("a mail client in a shutdown plan") {
        test("is drained while draining and closed while releasing") {
            val client = RecordingSmtpClient(name = "mail")
            val report = coroutineScope {
                val shutdown = shutdown(this) { mailClient(client) }
                shutdown.initiate()
            }

            client.state.value shouldBe MailClientState.Closed
            report.phases.map { phase -> phase.phase } shouldBe listOf(ShutdownPhase.Drain, ShutdownPhase.Release)
            report.tasks.map { task -> task.name } shouldBe listOf(
                ShutdownTaskName("mail-drain"),
                ShutdownTaskName("mail-close"),
            )
            report.isClean shouldBe true
        }

        test("uses the name it is given for its tasks") {
            val client = RecordingSmtpClient()
            val report = coroutineScope {
                val shutdown = shutdown(this) { mailClient(client = client, name = "outbox") }
                shutdown.initiate()
            }

            report.tasks.map { task -> task.name.value } shouldBe listOf("outbox-drain", "outbox-close")
        }
    }

    context("a mail client adopted by a running shutdown") {
        test("is registered and closed when the shutdown runs") {
            val client = RecordingSmtpClient(name = "adopted")
            coroutineScope {
                val shutdown = shutdown(this)
                shutdown.adopt(client).shouldBeInstanceOf<ShutdownRegistration.Registered>()
                shutdown.initiate()
            }

            client.state.value shouldBe MailClientState.Closed
        }
    }
})
