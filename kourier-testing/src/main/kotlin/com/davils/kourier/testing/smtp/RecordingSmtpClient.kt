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

package com.davils.kourier.testing.smtp

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.ReasonCode
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.smtp.SmtpClient
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration

/**
 * An SMTP client that records the mails it is given instead of sending them, for tests of code that sends mail.
 *
 * @property name the name of the client; `recording` by default.
 * @param result the result of every send.
 * @since 1.0.0
 */
public class RecordingSmtpClient(
    override val name: String = "recording",
    private val result: (Mail) -> SmtpSendResult = ::deliveredResultOf,
) : SmtpClient {
    private val mutableState = MutableStateFlow(MailClientState.Open)

    private val recorded = MutableStateFlow<List<Mail>>(emptyList())

    override val state: StateFlow<MailClientState> = mutableState.asStateFlow()

    /**
     * The mails it was given, in order.
     *
     * @since 1.0.0
     */
    public val mails: StateFlow<List<Mail>> = recorded.asStateFlow()

    override suspend fun send(mail: Mail): SmtpSendResult {
        if (mutableState.value != MailClientState.Open) return SmtpSendResult.Closed
        recorded.update { mails -> mails + mail }
        return result(mail)
    }

    override suspend fun connect(): Outcome<Unit, SmtpFailure> {
        val isOpen = mutableState.value == MailClientState.Open
        return Outcome.Success(Unit).takeIf { isOpen } ?: Outcome.Failure(SmtpFailure.ConnectionFailed(NOT_OPEN))
    }

    override suspend fun drain(timeout: Duration): Boolean {
        mutableState.compareAndSet(expect = MailClientState.Open, update = MailClientState.Draining)
        return true
    }

    override suspend fun close() {
        mutableState.value = MailClientState.Closed
    }

    override suspend fun check(): Health = when (mutableState.value) {
        MailClientState.Open -> Health.Up
        MailClientState.Draining -> Health.degraded(ReasonCode.StateMatched)
        MailClientState.Closed -> Health.down(ReasonCode.StateMatched)
    }

    private companion object {
        private const val NOT_OPEN: String = "the client is draining or closed"
    }
}
