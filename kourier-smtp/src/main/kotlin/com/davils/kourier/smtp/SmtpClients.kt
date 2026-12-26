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

package com.davils.kourier.smtp

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.core.transport.MailEndpoint
import com.davils.kourier.core.transport.SocketTransport
import com.davils.kourier.smtp.auth.Authenticator
import com.davils.kourier.smtp.builder.SmtpClientBuilder
import com.davils.kourier.smtp.builder.SmtpClientConfiguration
import com.davils.kourier.smtp.resilience.DefaultResilience
import com.davils.kourier.smtp.runtime.PooledSmtpClient
import com.davils.kourier.smtp.session.SessionOpener
import kotlinx.coroutines.CoroutineScope

/**
 * Builds an SMTP client configured by [block].
 *
 * The client runs its background work, the eviction of idle sessions, in [scope]; cancelling the scope stops it, but
 * only [SmtpClient.close] ends the sessions politely. All network I/O is asynchronous: no thread is blocked while the
 * client waits for the server.
 *
 * ```
 * val client = smtpClient(scope) {
 *     server {
 *         host = "smtp.example.com"
 *         tls = mailTls(crypto)
 *     }
 *     credentials = MailCredentials.Password("jane", SecretText.of(password))
 *     logger = logging.logger("mail")
 * }
 * ```
 *
 * @param scope the scope of the background work.
 * @param block configures the client.
 * @return the open client.
 * @throws com.davils.kore.core.validation.report.ValidationException if the configuration is invalid.
 * @since 1.0.0
 */
@OptIn(DavilsInternal::class)
public fun smtpClient(scope: CoroutineScope, block: SmtpClientBuilder.() -> Unit): SmtpClient {
    val builder = SmtpClientBuilder()
    builder.block()
    val configuration = builder.build()
    val server = configuration.server
    val endpoint = MailEndpoint(
        host = server.host,
        port = server.port.value,
        security = server.security,
        tls = server.tls,
    )
    val opener = SessionOpener(
        transport = SocketTransport(
            endpoint = endpoint,
            connectTimeout = configuration.timeouts.connect,
            tasks = configuration.dispatcher,
        ),
        server = server,
        timeouts = configuration.timeouts,
        authenticator = sourceOf(configuration)?.let(::Authenticator),
    )
    return PooledSmtpClient(
        configuration = configuration,
        resilience = configuration.resilience ?: DefaultResilience.of(configuration),
        scope = scope,
        opener = opener::open,
    )
}

@OptIn(DavilsInternal::class)
private fun sourceOf(configuration: SmtpClientConfiguration): CredentialsSource? = CredentialsSource.ofOrNull(
    credentials = configuration.credentials,
    provider = configuration.credentialsProvider,
    timeout = configuration.timeouts.credentials,
)
