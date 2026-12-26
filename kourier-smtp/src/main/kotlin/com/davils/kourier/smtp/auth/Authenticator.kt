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

package com.davils.kourier.smtp.auth

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.auth.CredentialsFailure
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.protocol.Capabilities
import com.davils.kourier.smtp.protocol.SmtpConversation
import com.davils.kourier.smtp.protocol.SmtpReply

internal class Authenticator(private val source: CredentialsSource) {
    suspend fun authenticate(conversation: SmtpConversation, capabilities: Capabilities): AuthOutcome {
        if (!conversation.isSecure) return unavailable(INSECURE)
        val outcome = source.lend { credentials -> authenticated(conversation, credentials, capabilities) }
        return when (outcome) {
            is Outcome.Success -> outcome.value
            is Outcome.Failure -> unfetched(outcome.failure)
        }
    }

    private suspend fun authenticated(
        conversation: SmtpConversation,
        credentials: MailCredentials,
        capabilities: Capabilities,
    ): AuthOutcome {
        val mechanism = mechanismFor(credentials, capabilities.authentication) ?: return unavailable(NO_MECHANISM)
        return outcomeOf(mechanism.authenticate(conversation))
    }

    private fun unfetched(failure: CredentialsFailure): AuthOutcome =
        AuthOutcome.Failed(SmtpFailure.AuthenticationUnavailable(failure.reason, isTransient = true))

    private fun outcomeOf(reply: SmtpReply): AuthOutcome =
        AuthOutcome.Authenticated.takeIf { reply.code == AUTHENTICATED }
            ?: AuthOutcome.Failed(SmtpFailure.AuthenticationFailed(reply))

    private fun mechanismFor(credentials: MailCredentials, offered: Set<String>): AuthMechanism? = when (credentials) {
        is MailCredentials.Password -> passwordMechanism(credentials, offered)
        is MailCredentials.OAuth2 -> XOAuth2Mechanism(credentials).takeIf { XOAUTH2 in offered }
    }

    private fun passwordMechanism(credentials: MailCredentials.Password, offered: Set<String>): AuthMechanism? {
        if (PLAIN in offered) return PlainMechanism(credentials)
        return LoginMechanism(credentials).takeIf { LOGIN in offered }
    }

    private fun unavailable(reason: String): AuthOutcome =
        AuthOutcome.Failed(SmtpFailure.AuthenticationUnavailable(reason))

    private companion object {
        private const val AUTHENTICATED: Int = 235
        private const val INSECURE: String = "credentials are only sent over TLS"
        private const val NO_MECHANISM: String = "the server offers none of the mechanisms the credentials support"
        private const val PLAIN: String = "PLAIN"
        private const val LOGIN: String = "LOGIN"
        private const val XOAUTH2: String = "XOAUTH2"
    }
}
