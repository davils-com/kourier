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

package com.davils.kourier.smtp.fixture

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.smtp.auth.Authenticator
import com.davils.kourier.smtp.builder.SmtpServer
import com.davils.kourier.smtp.builder.SmtpServerBuilder
import com.davils.kourier.smtp.builder.SmtpTimeouts
import com.davils.kourier.smtp.builder.SmtpTimeoutsBuilder
import com.davils.kourier.smtp.session.SessionOpener
import com.davils.kourier.smtp.session.SessionOpening
import com.davils.kourier.smtp.session.SmtpSession
import com.davils.krypt.core.SecretText

internal const val HOST: String = "mail.example.com"

internal val CREDENTIALS: MailCredentials = MailCredentials.Password("kourier", SecretText.of("s3cret"))

internal fun serverOf(security: MailSecurity = MailSecurity.StartTls): SmtpServer {
    val builder = SmtpServerBuilder()
    builder.host = HOST
    builder.security = security
    builder.tls = TLS
    return builder.build()
}

internal fun timeouts(): SmtpTimeouts = SmtpTimeoutsBuilder().build()

internal fun openerOf(
    server: FakeSmtpServer,
    security: MailSecurity = MailSecurity.StartTls,
    source: CredentialsSource? = sourceOf(CredentialsProvider.of(CREDENTIALS)),
): SessionOpener = SessionOpener(
    transport = server,
    server = serverOf(security),
    timeouts = timeouts(),
    authenticator = source?.let(::Authenticator),
)

internal fun sourceOf(provider: CredentialsProvider): CredentialsSource =
    CredentialsSource(provider, timeouts().credentials)

internal suspend fun sessionOn(server: FakeSmtpServer): SmtpSession {
    val opening = openerOf(server).open()
    return (opening as SessionOpening.Opened).session
}
