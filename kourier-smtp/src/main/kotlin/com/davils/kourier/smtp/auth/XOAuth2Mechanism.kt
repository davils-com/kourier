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

internal class XOAuth2Mechanism(private val credentials: MailCredentials.OAuth2) : AuthMechanism {
    override suspend fun authenticate(conversation: SmtpConversation): SmtpReply {
        val token = credentials.token()
        val response = "user=${credentials.username}\u0001auth=Bearer ${token.revealText()}\u0001\u0001"
        val reply = conversation.command("AUTH XOAUTH2 " + Base64.encode(response.encodeToByteArray()))
        if (reply.code != CHALLENGE) return reply
        return conversation.command("")
    }

    private companion object {
        private const val CHALLENGE: Int = 334
    }
}
