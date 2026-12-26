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
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.auth.CredentialsFailure
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.auth.revealText
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.Capabilities
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.ImapConversation
import com.davils.kourier.imap.protocol.command.ImapArgument
import com.davils.kourier.imap.protocol.command.ImapCommand

internal class Authenticator(private val source: CredentialsSource) {
    suspend fun authenticate(conversation: ImapConversation, capabilities: Capabilities): AuthOutcome {
        val outcome = source.lend { credentials -> authenticated(conversation, credentials, capabilities) }
        return when (outcome) {
            is Outcome.Success -> outcome.value
            is Outcome.Failure -> unfetched(outcome.failure)
        }
    }

    private suspend fun authenticated(
        conversation: ImapConversation,
        credentials: MailCredentials,
        capabilities: Capabilities,
    ): AuthOutcome {
        val plan = AuthPlans.of(credentials, capabilities)
            ?: return AuthOutcome.Failed(ImapFailure.AuthenticationUnavailable(NO_MECHANISM))
        return AuthPlans.outcomeOf(executed(conversation, plan))
    }

    private fun unfetched(failure: CredentialsFailure): AuthOutcome =
        AuthOutcome.Failed(ImapFailure.AuthenticationUnavailable(failure.reason, isTransient = true))

    private suspend fun executed(conversation: ImapConversation, plan: AuthPlan): CommandResult = when (plan) {
        is AuthPlan.Sasl -> {
            challenged(conversation, plan)
        }

        is AuthPlan.Login -> {
            val user = ImapArgument.Text(plan.user)
            val password = ImapArgument.Text(plan.password.revealText())
            conversation.execute(ImapCommand.of(ImapCommand.LOGIN, user, password))
        }
    }

    private suspend fun challenged(conversation: ImapConversation, plan: AuthPlan.Sasl): CommandResult {
        val pending = ArrayDeque(plan.answers)
        val initial = listOfNotNull(plan.initial).map { response -> ImapArgument.Atom(response.revealText()) }
        val command = ImapCommand(ImapCommand.AUTHENTICATE, listOf(ImapArgument.Atom(plan.mechanism)) + initial)
        return conversation.execute(command) { _ -> pending.removeFirstOrNull()?.revealText() ?: CANCEL }
    }

    private companion object {
        private const val CANCEL: String = ""
        private const val NO_MECHANISM: String = "the server offers none of the mechanisms the credentials support"
    }
}
