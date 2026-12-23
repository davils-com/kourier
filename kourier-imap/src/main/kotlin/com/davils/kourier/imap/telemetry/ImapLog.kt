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

package com.davils.kourier.imap.telemetry

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.kheck.LogLevel
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.imap.ImapEvent

private const val SERVER: String = "server"
private const val STATE: String = "state"
private const val OPERATION: String = "operation"
private const val MAILBOX: String = "mailbox"
private const val ATTEMPTS: String = "attempts"
private const val REASON: String = "reason"

@OptIn(DavilsInternal::class)
internal class ImapLog(private val log: LogWriter, private val server: String) {
    val isLogging: Boolean get() = log.isEnabled(LogLevel.Debug)

    fun changed(state: MailClientState) {
        log.write(LogLevel.Info) {
            field(name = SERVER, value = server)
            field(name = STATE, value = state.name.lowercase())
            "The IMAP client changed its state"
        }
    }

    @Suppress("CyclomaticComplexMethod")
    fun record(event: ImapEvent) {
        when (event) {
            is ImapEvent.SessionOpened -> {
                session("Opened a session with the mail server")
            }

            is ImapEvent.SessionClosed -> {
                session("Closed a session with the mail server")
            }

            is ImapEvent.SessionFailed -> {
                sessionFailed(event)
            }

            is ImapEvent.Rejected -> {
                rejected(event)
            }

            is ImapEvent.Failed -> {
                failed(event)
            }

            is ImapEvent.Refused -> {
                refused(event)
            }

            is ImapEvent.WatchStarted -> {
                watch(
                    mailbox = event.mailbox.toString(),
                    message = "Started to watch a mailbox",
                )
            }

            is ImapEvent.WatchStopped -> {
                watch(
                    mailbox = event.mailbox.toString(),
                    message = "Stopped watching a mailbox",
                )
            }

            is ImapEvent.WatchInterrupted -> {
                interrupted(event)
            }
        }
    }

    private fun session(message: String) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            message
        }
    }

    private fun sessionFailed(event: ImapEvent.SessionFailed) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = REASON, value = event.failure.name)
            "Could not open a session with the mail server"
        }
    }

    private fun rejected(event: ImapEvent.Rejected) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = OPERATION, value = event.operation.name)
            field(name = REASON, value = event.failure.name)
            "The mail server rejected an operation"
        }
    }

    private fun failed(event: ImapEvent.Failed) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = OPERATION, value = event.operation.name)
            field(name = REASON, value = event.failure.name)
            field(ATTEMPTS, event.attempts)
            "An operation failed"
        }
    }

    private fun refused(event: ImapEvent.Refused) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = OPERATION, value = event.operation.name)
            "Refused to run an operation"
        }
    }

    private fun watch(mailbox: String, message: String) {
        log.write(LogLevel.Info) {
            field(name = SERVER, value = server)
            field(name = MAILBOX, value = mailbox)
            message
        }
    }

    private fun interrupted(event: ImapEvent.WatchInterrupted) {
        log.write(LogLevel.Warn) {
            field(name = SERVER, value = server)
            field(name = MAILBOX, value = event.mailbox.toString())
            field(name = REASON, value = event.failure.name)
            "A watch of a mailbox was interrupted and starts again"
        }
    }
}
