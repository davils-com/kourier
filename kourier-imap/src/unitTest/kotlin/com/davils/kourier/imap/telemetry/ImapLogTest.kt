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

package com.davils.kourier.imap.telemetry

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.record.LogValue
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.imap.ImapEvent
import com.davils.kourier.imap.ImapOperation
import com.davils.kourier.imap.fixture.RecordingLogger
import com.davils.kourier.imap.fixture.RecordingLogger.LoggedEvent
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailureKind
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val SERVER: String = "mail.example.com:993"
private const val REASON: String = "reason"
private const val ATTEMPTS: Int = 3

private val inbox: ImapMailboxName = ImapMailboxName("INBOX")
private val server: Pair<String, LogValue> = "server" to LogValue.Text(SERVER)
private val mailbox: Pair<String, LogValue> = "mailbox" to LogValue.Text("INBOX")

private val failed: ImapEvent = ImapEvent.Failed(
    server = SERVER,
    operation = ImapOperation.Status,
    failure = ImapFailureKind.ConnectionLost,
    attempts = ATTEMPTS,
)

private val sessions: List<ImapEvent> = listOf(
    ImapEvent.SessionOpened(SERVER),
    ImapEvent.SessionFailed(SERVER, ImapFailureKind.TimedOut),
    ImapEvent.SessionClosed(SERVER),
)

private val operations: List<ImapEvent> = listOf(
    ImapEvent.Rejected(SERVER, ImapOperation.Search, ImapFailureKind.CommandRejected),
    failed,
    ImapEvent.Refused(SERVER, ImapOperation.Create),
)

private val watches: List<ImapEvent> = listOf(
    ImapEvent.WatchStarted(SERVER, inbox),
    ImapEvent.WatchStopped(SERVER, inbox),
)

private val interrupted: ImapEvent =
    ImapEvent.WatchInterrupted(SERVER, inbox, ImapFailureKind.ConnectionLost)

private fun recorded(event: ImapEvent): LoggedEvent {
    val logger = RecordingLogger()
    ImapLog(LogWriter(logger), SERVER).record(event)
    return logger.entries.single()
}

class ImapLogTest : FunSpec({
    context("the client") {
        test("is logged at info with its state when it changes") {
            val logger = RecordingLogger()

            ImapLog(LogWriter(logger), SERVER).changed(MailClientState.Draining)

            val entry = logger.entries.single()
            entry.level shouldBe LogLevel.Info
            entry.event.fields shouldBe mapOf(server, "state" to LogValue.Text("draining"))
        }

        test("builds events for its log once the logger takes debug") {
            ImapLog(LogWriter(RecordingLogger(threshold = LogLevel.Debug)), SERVER).isLogging shouldBe true
            ImapLog(LogWriter(RecordingLogger(threshold = LogLevel.Info)), SERVER).isLogging shouldBe false
        }
    }

    context("the sessions and the operations of the client") {
        test("are logged at debug") {
            val entries = (sessions + operations).map(::recorded)

            entries.map { entry -> entry.level }.distinct() shouldBe listOf(LogLevel.Debug)
        }

        test("name an operation and a failure by their kind") {
            val rejected = recorded(operations.first())

            rejected.event.fields shouldBe mapOf(
                server,
                "operation" to LogValue.Text("Search"),
                REASON to LogValue.Text("CommandRejected"),
            )
            recorded(failed).event.fields["attempts"] shouldBe LogValue.Integer(ATTEMPTS.toLong())
        }
    }

    context("A watch of a mailbox") {
        test("is logged at info with the mailbox when it starts and when it stops") {
            val entries = watches.map(::recorded)

            entries.map { entry -> entry.level }.distinct() shouldBe listOf(LogLevel.Info)
            entries.first().event.fields shouldBe mapOf(server, mailbox)
        }

        test("warns with the kind of failure when it is interrupted") {
            val entry = recorded(interrupted)

            entry.level shouldBe LogLevel.Warn
            entry.event.fields shouldBe mapOf(server, mailbox, REASON to LogValue.Text("ConnectionLost"))
        }
    }

    context("a logger that takes nothing") {
        test("receives no record") {
            val log = ImapLog(LogWriter(Logger.None), SERVER)

            log.changed(MailClientState.Closed)
            val events = buildList {
                addAll(sessions)
                addAll(operations)
                addAll(watches)
                add(interrupted)
            }
            events.forEach(log::record)

            log.isLogging shouldBe false
        }
    }
})
