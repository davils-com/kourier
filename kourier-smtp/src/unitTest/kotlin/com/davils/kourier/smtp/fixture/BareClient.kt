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

package com.davils.kourier.smtp.fixture

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.HealthIndicator
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.smtp.SmtpClient
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.outcome.SmtpSendResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

internal object BareClient : SmtpClient, HealthIndicator by HealthIndicator({ Health.Up }) {
    override val name: String get() = "fake"

    override val state: StateFlow<MailClientState> = MutableStateFlow(MailClientState.Open)

    override suspend fun send(mail: Mail): SmtpSendResult = SmtpSendResult.Closed

    override suspend fun drain(timeout: Duration): Boolean = true

    override suspend fun close(): Unit = Unit
}
