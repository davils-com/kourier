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

package com.davils.kourier.smtp.session

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.transport.MailConnection
import com.davils.kourier.core.transport.MailTransport
import com.davils.kourier.smtp.auth.AuthOutcome
import com.davils.kourier.smtp.auth.Authenticator
import com.davils.kourier.smtp.builder.SmtpServer
import com.davils.kourier.smtp.builder.SmtpTimeouts
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.protocol.Capabilities
import com.davils.kourier.smtp.protocol.SmtpConversation
import com.davils.kourier.smtp.protocol.SmtpReply
import java.io.IOException

internal class SessionOpener(
    private val transport: MailTransport,
    private val server: SmtpServer,
    private val timeouts: SmtpTimeouts,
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
        val conversation = SmtpConversation(connection, timeouts.command)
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

    private suspend fun handshake(conversation: SmtpConversation): Handshake {
        val greeting = conversation.reply()
        if (greeting.code != READY) return Handshake.Refused(SmtpFailure.ServiceUnavailable(greeting))
        val greeted = hello(conversation)
        val secured = greeted.then { capabilities -> secured(conversation, capabilities) }
        return secured.then { capabilities -> authenticated(conversation, capabilities) }
    }

    private suspend fun hello(conversation: SmtpConversation): Handshake {
        val extended = conversation.command("EHLO ${server.heloName}")
        if (extended.isSuccess || extended.code !in UNRECOGNIZED) return greeted(extended, Capabilities.of(extended))
        val basic = conversation.command("HELO ${server.heloName}")
        return greeted(basic, Capabilities.NONE)
    }

    private fun greeted(reply: SmtpReply, capabilities: Capabilities): Handshake =
        Handshake.Ready(capabilities).takeIf { reply.isSuccess }
            ?: Handshake.Refused(SmtpFailure.ServiceUnavailable(reply))

    private suspend fun secured(conversation: SmtpConversation, capabilities: Capabilities): Handshake {
        if (server.security != MailSecurity.StartTls) return Handshake.Ready(capabilities)
        return upgraded(conversation, capabilities)
    }

    private suspend fun upgraded(conversation: SmtpConversation, capabilities: Capabilities): Handshake {
        val isStarted = capabilities.isStartTlsOffered && conversation.command("STARTTLS").code == READY
        if (!isStarted) return Handshake.Refused(SmtpFailure.TlsUnavailable)
        conversation.upgradeToTls()
        return hello(conversation)
    }

    private suspend fun authenticated(conversation: SmtpConversation, capabilities: Capabilities): Handshake {
        val outcome = authenticator?.authenticate(conversation, capabilities) ?: AuthOutcome.Authenticated
        return when (outcome) {
            is AuthOutcome.Authenticated -> Handshake.Ready(capabilities)
            is AuthOutcome.Failed -> Handshake.Refused(outcome.failure)
        }
    }

    private suspend fun refused(conversation: SmtpConversation, failure: SmtpFailure): SessionOpening {
        sessionOf(conversation, Capabilities.NONE).quit()
        return SessionOpening.Failed(failure)
    }

    private fun sessionOf(conversation: SmtpConversation, capabilities: Capabilities): SmtpSession =
        SmtpSession(conversation = conversation, capabilities = capabilities, dataTimeout = timeouts.data)

    private companion object {
        private const val READY: Int = 220
        private val UNRECOGNIZED: Set<Int> = setOf(500, 502)
    }
}
