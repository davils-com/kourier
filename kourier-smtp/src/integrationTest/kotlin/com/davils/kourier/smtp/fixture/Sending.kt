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

import com.davils.konnect.core.port.Port
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.smtp.SmtpClient
import com.davils.kourier.smtp.builder.SmtpClientBuilder
import com.davils.kourier.smtp.smtpClient
import com.davils.krypt.core.SecretText
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

internal val MAILPIT_CREDENTIALS: MailCredentials =
    MailCredentials.Password(MAILPIT_USER, SecretText.of(MAILPIT_PASSWORD))

internal suspend fun <T> sending(
    target: SmtpTarget,
    configure: SmtpClientBuilder.() -> Unit = {},
    block: suspend (SmtpClient) -> T,
): T = coroutineScope {
    val secured = target.tls?.invoke(target.pki)
    val client = smtpClient(this) {
        server {
            host = "localhost"
            port = Port(target.port)
            security = target.security
            tls = secured
        }
        credentials = MAILPIT_CREDENTIALS
        configure()
    }
    try {
        block(client)
    } finally {
        withContext(NonCancellable) { client.close() }
    }
}
