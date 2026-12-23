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

package com.davils.kourier.smtp.telemetry

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.kheck.LogLevel
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.smtp.SmtpEvent

private const val SERVER: String = "server"
private const val STATE: String = "state"
private const val MESSAGE: String = "message"
private const val RECIPIENTS: String = "recipients"
private const val ATTEMPTS: String = "attempts"
private const val REASON: String = "reason"

@OptIn(DavilsInternal::class)
internal class SmtpLog(private val log: LogWriter, private val server: String) {
    val isLogging: Boolean get() = log.isEnabled(LogLevel.Debug)

    fun changed(state: MailClientState) {
        log.write(LogLevel.Info) {
            field(name = SERVER, value = server)
            field(name = STATE, value = state.name.lowercase())
            "The SMTP client changed its state"
        }
    }

    fun record(event: SmtpEvent) {
        when (event) {
            is SmtpEvent.SessionOpened -> session("Opened a session with the mail server")
            is SmtpEvent.SessionClosed -> session("Closed a session with the mail server")
            is SmtpEvent.SessionFailed -> sessionFailed(event)
            is SmtpEvent.Delivered -> delivered(event)
            is SmtpEvent.Rejected -> rejected(event)
            is SmtpEvent.Failed -> failed(event)
            is SmtpEvent.Refused -> refused(event)
        }
    }

    private fun session(message: String) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            message
        }
    }

    private fun sessionFailed(event: SmtpEvent.SessionFailed) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = REASON, value = event.failure.name)
            "Could not open a session with the mail server"
        }
    }

    private fun delivered(event: SmtpEvent.Delivered) {
        log.write(LogLevel.Trace) {
            field(name = SERVER, value = server)
            field(name = MESSAGE, value = event.messageId)
            field(RECIPIENTS, event.recipients)
            field(ATTEMPTS, event.attempts)
            "Delivered a mail"
        }
    }

    private fun rejected(event: SmtpEvent.Rejected) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = MESSAGE, value = event.messageId)
            field(name = REASON, value = event.failure.name)
            "The mail server rejected a mail"
        }
    }

    private fun failed(event: SmtpEvent.Failed) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = MESSAGE, value = event.messageId)
            field(name = REASON, value = event.failure.name)
            field(ATTEMPTS, event.attempts)
            "Could not deliver a mail"
        }
    }

    private fun refused(event: SmtpEvent.Refused) {
        log.write(LogLevel.Debug) {
            field(name = SERVER, value = server)
            field(name = MESSAGE, value = event.messageId)
            "The resilience policy refused to send a mail"
        }
    }
}
