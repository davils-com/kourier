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

package com.davils.kourier.imap.auth

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.auth.revealText
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.Capabilities
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.krypt.core.SecretText
import kotlin.io.encoding.Base64

internal object AuthPlans {
    private const val PLAIN: String = "PLAIN"
    private const val LOGIN: String = "LOGIN"
    private const val XOAUTH2: String = "XOAUTH2"

    suspend fun of(credentials: MailCredentials, capabilities: Capabilities): AuthPlan? = when (credentials) {
        is MailCredentials.Password -> passwordPlan(credentials, capabilities)
        is MailCredentials.OAuth2 -> oauthPlan(credentials, capabilities)
    }

    fun outcomeOf(result: CommandResult): AuthOutcome {
        if (!result.isSuccess) return AuthOutcome.Failed(ImapFailure.AuthenticationFailed(result.completion))
        return AuthOutcome.Authenticated(
            Capabilities.ofCode(result.completion) ?: Capabilities.ofResponses(result.untagged),
        )
    }

    private fun passwordPlan(credentials: MailCredentials.Password, capabilities: Capabilities): AuthPlan? {
        val user = credentials.username
        val secret = credentials.password.revealText()
        if (PLAIN in capabilities.authentication) return sasl(PLAIN, encoded("\u0000$user\u0000$secret"), capabilities)
        return loginPlan(credentials, capabilities)
    }

    private fun loginPlan(credentials: MailCredentials.Password, capabilities: Capabilities): AuthPlan? {
        val answers = listOf(encoded(credentials.username), encoded(credentials.password.revealText()))
        if (LOGIN in capabilities.authentication) return AuthPlan.Sasl(LOGIN, initial = null, answers = answers)
        return AuthPlan.Login(credentials.username, credentials.password).takeUnless { capabilities.isLoginDisabled }
    }

    private suspend fun oauthPlan(credentials: MailCredentials.OAuth2, capabilities: Capabilities): AuthPlan? {
        if (XOAUTH2 !in capabilities.authentication) return null
        val token = credentials.token()
        val response = encoded("user=${credentials.username}\u0001auth=Bearer ${token.revealText()}\u0001\u0001")
        return sasl(XOAUTH2, response, capabilities)
    }

    private fun sasl(mechanism: String, response: SecretText, capabilities: Capabilities): AuthPlan.Sasl {
        if (capabilities.isSaslIrOffered) return AuthPlan.Sasl(mechanism, initial = response, answers = emptyList())
        return AuthPlan.Sasl(mechanism, initial = null, answers = listOf(response))
    }

    private fun encoded(text: String): SecretText = SecretText.of(Base64.encode(text.encodeToByteArray()))
}
