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

package com.davils.kourier.imap.fixture

import com.davils.kollect.core.meterRegistry
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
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
import com.davils.krypt.core.SecretText
import io.kotest.core.test.TestScope
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler

private const val DEPTH: Int = 8
private const val LINE: Int = 8192

internal class ClientSetup(scope: TestScope, block: ImapClientBuilder.() -> Unit = {}) {
    val server = FakeImapServer()

    val registry = meterRegistry()

    private val configuration: ImapClientConfiguration = configurationOf(scope, block)

    val client = PooledImapClient(
        configuration = configuration,
        resilience = configuration.resilience ?: DefaultResilience.of(configuration),
        reads = ReadActions(
            FetchResponses(BodyStructures(DEPTH), MimeParser(MimeLimits(maxParts = DEPTH, maxDepth = DEPTH))),
        ),
        scope = scope.backgroundScope,
        opener = openerOf(server, configuration)::open,
    )

    private fun configurationOf(scope: TestScope, block: ImapClientBuilder.() -> Unit): ImapClientConfiguration {
        val builder = ImapClientBuilder()
        builder.server {
            host = "imap.example.com"
            tls = TLS
        }
        builder.credentials = MailCredentials.Password("kourier", SecretText.of("s3cret"))
        builder.meters = registry
        builder.timeSource = scope.testScheduler.timeSource
        builder.block()
        return builder.build()
    }
}

private fun openerOf(server: FakeImapServer, configuration: ImapClientConfiguration): SessionOpener = SessionOpener(
    transport = server,
    security = MailSecurity.Implicit,
    timeouts = ConversationTimeouts(
        command = configuration.timeouts.command,
        transfer = configuration.timeouts.transfer,
    ),
    limits = ProtocolLimits(maxLineLength = LINE, maxLiteral = LINE.toLong(), maxDepth = DEPTH),
    authenticator = sourceOf(configuration)?.let(::Authenticator),
)

private fun sourceOf(configuration: ImapClientConfiguration): CredentialsSource? = CredentialsSource.ofOrNull(
    credentials = configuration.credentials,
    provider = configuration.credentialsProvider,
    timeout = configuration.timeouts.credentials,
)
