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
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.auth.revealText
import com.davils.kourier.smtp.protocol.SmtpConversation
import com.davils.kourier.smtp.protocol.SmtpReply
import kotlin.io.encoding.Base64

internal class LoginMechanism(private val credentials: MailCredentials.Password) : AuthMechanism {
    override suspend fun authenticate(conversation: SmtpConversation): SmtpReply {
        val started = conversation.command("AUTH LOGIN")
        val named = answered(conversation, started, credentials.username)
        return answered(conversation, named, credentials.password.revealText())
    }

    private suspend fun answered(conversation: SmtpConversation, challenge: SmtpReply, answer: String): SmtpReply {
        if (challenge.code != CHALLENGE) return challenge
        return conversation.command(encoded(answer))
    }

    private fun encoded(text: String): String = Base64.encode(text.encodeToByteArray())

    private companion object {
        private const val CHALLENGE: Int = 334
    }
}
