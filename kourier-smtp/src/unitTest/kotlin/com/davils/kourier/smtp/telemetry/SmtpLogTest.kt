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

@file:OptIn(DavilsInternal::class)

package com.davils.kourier.smtp.telemetry

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.record.LogValue
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.smtp.SmtpEvent
import com.davils.kourier.smtp.fixture.RecordingLogger
import com.davils.kourier.smtp.fixture.RecordingLogger.LoggedEvent
import com.davils.kourier.smtp.outcome.SmtpFailureKind
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val SERVER: String = "mail.example.com:587"
private const val MESSAGE_ID: String = "<1@example.com>"
private const val REASON: String = "reason"
private const val ATTEMPTS: Int = 3

private val server: Pair<String, LogValue> = "server" to LogValue.Text(SERVER)
private val message: Pair<String, LogValue> = "message" to LogValue.Text(MESSAGE_ID)

private val delivered: SmtpEvent =
    SmtpEvent.Delivered(server = SERVER, messageId = MESSAGE_ID, recipients = 2, attempts = 1)

private val failed: SmtpEvent = SmtpEvent.Failed(
    server = SERVER,
    messageId = MESSAGE_ID,
    failure = SmtpFailureKind.ConnectionLost,
    attempts = ATTEMPTS,
)

private val sessions: List<SmtpEvent> = listOf(
    SmtpEvent.SessionOpened(SERVER),
    SmtpEvent.SessionFailed(SERVER, SmtpFailureKind.TimedOut),
    SmtpEvent.SessionClosed(SERVER),
)

private val refusals: List<SmtpEvent> = listOf(
    SmtpEvent.Rejected(server = SERVER, messageId = MESSAGE_ID, failure = SmtpFailureKind.SenderRejected),
    failed,
    SmtpEvent.Refused(server = SERVER, messageId = MESSAGE_ID),
)

private fun recorded(event: SmtpEvent): LoggedEvent {
    val logger = RecordingLogger()
    SmtpLog(LogWriter(logger), SERVER).record(event)
    return logger.entries.single()
}

class SmtpLogTest : FunSpec({
    context("the client") {
        test("is logged at info with its state when it changes") {
            val logger = RecordingLogger()

            SmtpLog(LogWriter(logger), SERVER).changed(MailClientState.Draining)

            val entry = logger.entries.single()
            entry.level shouldBe LogLevel.Info
            entry.event.fields shouldBe mapOf(server, "state" to LogValue.Text("draining"))
        }

        test("builds events for its log once the logger takes debug") {
            SmtpLog(LogWriter(RecordingLogger(threshold = LogLevel.Debug)), SERVER).isLogging shouldBe true
            SmtpLog(LogWriter(RecordingLogger(threshold = LogLevel.Info)), SERVER).isLogging shouldBe false
        }
    }

    context("the sessions of the client") {
        test("are logged at debug, with the kind of failure when one cannot be opened") {
            val entries = sessions.map(::recorded)

            entries.map { entry -> entry.level }.distinct() shouldBe listOf(LogLevel.Debug)
            entries[1].event.fields shouldBe mapOf(server, REASON to LogValue.Text("TimedOut"))
        }
    }

    context("a message") {
        test("is traced with its id, the number of its recipients and its attempts when it is delivered") {
            val entry = recorded(delivered)

            entry.level shouldBe LogLevel.Trace
            entry.event.fields shouldBe mapOf(
                server,
                message,
                "recipients" to LogValue.Integer(2L),
                "attempts" to LogValue.Integer(1L),
            )
        }

        test("is logged at debug when it is rejected, fails or is refused") {
            val entries = refusals.map(::recorded)

            entries.map { entry -> entry.level }.distinct() shouldBe listOf(LogLevel.Debug)
            entries.first().event.fields shouldBe mapOf(server, message, REASON to LogValue.Text("SenderRejected"))
            recorded(failed).event.fields["attempts"] shouldBe LogValue.Integer(ATTEMPTS.toLong())
            entries.last().event.fields shouldBe mapOf(server, message)
        }
    }

    context("a logger that takes nothing") {
        test("receives no record") {
            val log = SmtpLog(LogWriter(Logger.None), SERVER)

            log.changed(MailClientState.Closed)
            val events = buildList {
                addAll(sessions)
                add(delivered)
                addAll(refusals)
            }
            events.forEach(log::record)

            log.isLogging shouldBe false
        }
    }
})
