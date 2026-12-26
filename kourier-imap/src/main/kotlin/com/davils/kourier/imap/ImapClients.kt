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

package com.davils.kourier.imap

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.core.transport.MailEndpoint
import com.davils.kourier.core.transport.SocketTransport
import com.davils.kourier.imap.action.ReadActions
import com.davils.kourier.imap.action.response.FetchResponses
import com.davils.kourier.imap.auth.Authenticator
import com.davils.kourier.imap.builder.ImapClientBuilder
import com.davils.kourier.imap.builder.ImapClientConfiguration
import com.davils.kourier.imap.fetch.BodyStructures
import com.davils.kourier.imap.mime.parser.MimeLimits
import com.davils.kourier.imap.mime.parser.MimeParser
import com.davils.kourier.imap.protocol.ConversationTimeouts
import com.davils.kourier.imap.protocol.ProtocolLimits
import com.davils.kourier.imap.resilience.DefaultResilience
import com.davils.kourier.imap.runtime.PooledImapClient
import com.davils.kourier.imap.session.SessionOpener
import kotlinx.coroutines.CoroutineScope

/**
 * Builds an IMAP client configured by [block].
 *
 * The client runs its background work, the eviction of idle sessions, in [scope]; cancelling the scope stops it, but
 * only [ImapClient.close] ends the sessions politely. Watches run in the coroutine that collects them. All network I/O
 * is asynchronous: no thread is blocked while the client waits for the server.
 *
 * ```
 * val client = imapClient(scope) {
 *     server {
 *         host = "imap.example.com"
 *         tls = mailTls(crypto)
 *     }
 *     credentials = MailCredentials.Password("jane", SecretText.of(password))
 * }
 * val unseen = client.mailbox(ImapMailboxName.INBOX).search { unseen() }
 * ```
 *
 * @param scope the scope of the background work.
 * @param block configures the client.
 * @return the open client.
 * @throws com.davils.kore.core.validation.report.ValidationException if the configuration is invalid.
 * @since 1.0.0
 */
public fun imapClient(scope: CoroutineScope, block: ImapClientBuilder.() -> Unit): ImapClient {
    val builder = ImapClientBuilder()
    builder.block()
    val configuration = builder.build()
    val server = configuration.server
    val limits = configuration.limits
    val opener = SessionOpener(
        transport = SocketTransport(
            endpoint = MailEndpoint(
                host = server.host,
                port = server.port.value,
                security = server.security,
                tls = server.tls,
            ),
            connectTimeout = configuration.timeouts.connect,
            tasks = configuration.dispatcher,
        ),
        security = server.security,
        timeouts = ConversationTimeouts(
            command = configuration.timeouts.command,
            transfer = configuration.timeouts.transfer,
        ),
        limits = protocolLimitsOf(configuration),
        authenticator = sourceOf(configuration)?.let(::Authenticator),
    )
    return PooledImapClient(
        configuration = configuration,
        resilience = configuration.resilience ?: DefaultResilience.of(configuration),
        reads = ReadActions(
            FetchResponses(
                BodyStructures(limits.maxDepth),
                MimeParser(MimeLimits(maxParts = limits.maxParts, maxDepth = limits.maxDepth)),
            ),
        ),
        scope = scope,
        opener = opener::open,
    )
}

private fun protocolLimitsOf(configuration: ImapClientConfiguration): ProtocolLimits {
    val limits = configuration.limits
    return ProtocolLimits(
        maxLineLength = limits.maxLineLength.bytes.toInt(),
        maxLiteral = limits.maxMessageSize.bytes,
        maxDepth = limits.maxDepth,
    )
}

private fun sourceOf(configuration: ImapClientConfiguration): CredentialsSource? = CredentialsSource.ofOrNull(
    credentials = configuration.credentials,
    provider = configuration.credentialsProvider,
    timeout = configuration.timeouts.credentials,
)
