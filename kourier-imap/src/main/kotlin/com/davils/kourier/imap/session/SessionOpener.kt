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

package com.davils.kourier.imap.session

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.transport.MailConnection
import com.davils.kourier.core.transport.MailTransport
import com.davils.kourier.imap.auth.AuthOutcome
import com.davils.kourier.imap.auth.Authenticator
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.Capabilities
import com.davils.kourier.imap.protocol.ConversationTimeouts
import com.davils.kourier.imap.protocol.ImapConversation
import com.davils.kourier.imap.protocol.ProtocolLimits
import com.davils.kourier.imap.protocol.command.ImapCommand
import java.io.IOException

internal class SessionOpener(
    private val transport: MailTransport,
    private val security: MailSecurity,
    private val timeouts: ConversationTimeouts,
    private val limits: ProtocolLimits,
    private val authenticator: Authenticator?,
) {
    suspend fun open(): SessionOpening {
        val connection = try {
            transport.connect()
        } catch (failure: IOException) {
            return SessionOpening.Failed(Failures.connecting(failure))
        }
        return opened(connection)
    }

    private suspend fun opened(connection: MailConnection): SessionOpening {
        var isConcluded = false
        try {
            val opening = negotiated(connection)
            isConcluded = true
            return opening
        } finally {
            if (!isConcluded) connection.close()
        }
    }

    private suspend fun negotiated(connection: MailConnection): SessionOpening {
        val conversation = ImapConversation(connection, timeouts, limits)
        val handshake = try {
            handshake(conversation)
        } catch (failure: IOException) {
            Handshake.Refused(Failures.during(failure))
        }
        return when (handshake) {
            is Handshake.Ready -> SessionOpening.Opened(sessionOf(conversation, handshake.capabilities))
            is Handshake.Refused -> refused(conversation, handshake.failure)
        }
    }

    private suspend fun handshake(conversation: ImapConversation): Handshake =
        when (val greeting = Greetings.of(conversation.next())) {
            is Greeting.Refused -> Handshake.Refused(greeting.failure)
            is Greeting.Accepted -> prepared(conversation, greeting)
        }

    private suspend fun prepared(conversation: ImapConversation, greeting: Greeting.Accepted): Handshake {
        val offered = greeting.capabilities ?: capabilitiesOf(conversation)
        return when (val secured = secured(conversation, offered)) {
            is Handshake.Ready -> authenticated(conversation, secured.capabilities, greeting.isPreAuthenticated)
            is Handshake.Refused -> secured
        }
    }

    private suspend fun secured(conversation: ImapConversation, capabilities: Capabilities): Handshake {
        if (security != MailSecurity.StartTls) return Handshake.Ready(capabilities)
        return upgraded(conversation, capabilities)
    }

    private suspend fun upgraded(conversation: ImapConversation, capabilities: Capabilities): Handshake {
        val isStarted = capabilities.isStartTlsOffered && conversation.execute(ImapCommand(STARTTLS)).isSuccess
        if (!isStarted) return Handshake.Refused(ImapFailure.TlsUnavailable)
        conversation.upgradeToTls()
        return Handshake.Ready(capabilitiesOf(conversation))
    }

    private suspend fun authenticated(
        conversation: ImapConversation,
        capabilities: Capabilities,
        isPreAuthenticated: Boolean,
    ): Handshake {
        if (isPreAuthenticated) return Handshake.Ready(capabilities)
        val outcome = authenticator?.authenticate(conversation, capabilities)
            ?: AuthOutcome.Failed(ImapFailure.AuthenticationUnavailable(NO_CREDENTIALS))
        return when (outcome) {
            is AuthOutcome.Authenticated -> Handshake.Ready(outcome.capabilities ?: capabilitiesOf(conversation))
            is AuthOutcome.Failed -> Handshake.Refused(outcome.failure)
        }
    }

    private suspend fun capabilitiesOf(conversation: ImapConversation): Capabilities {
        val result = conversation.execute(ImapCommand(CAPABILITY))
        return Capabilities.ofResponses(result.untagged) ?: Capabilities.NONE
    }

    private suspend fun refused(conversation: ImapConversation, failure: ImapFailure): SessionOpening {
        ImapSession(conversation, Capabilities.NONE).logout()
        return SessionOpening.Failed(failure)
    }

    private fun sessionOf(conversation: ImapConversation, capabilities: Capabilities): ImapSession {
        conversation.useLiteralPlus(capabilities.isLiteralPlusOffered)
        return ImapSession(conversation, capabilities)
    }

    private companion object {
        private const val STARTTLS: String = "STARTTLS"
        private const val CAPABILITY: String = "CAPABILITY"
        private const val NO_CREDENTIALS: String = "the server needs credentials, but none are configured"
    }
}
