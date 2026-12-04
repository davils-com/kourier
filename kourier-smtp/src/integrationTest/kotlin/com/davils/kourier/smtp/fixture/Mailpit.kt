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

package com.davils.kourier.smtp.fixture

import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.testing.tls.TestTls
import com.davils.krypt.tls.TlsContext
import io.kotest.core.extensions.install
import io.kotest.core.spec.Spec
import io.kotest.extensions.testcontainers.TestContainerSpecExtension
import kotlinx.coroutines.runBlocking

internal class Mailpit(private val container: MailpitContainer, private val pki: TestTls) {
    val api: MailpitApi by lazy { MailpitApi("http://${container.host}:${container.apiPort}") }

    fun target(security: MailSecurity, tls: ((TestTls) -> TlsContext)? = ::pinned): SmtpTarget =
        SmtpTarget(port = container.smtpPort, security = security, pki = pki, tls = tls)

    fun pinned(pki: TestTls): TlsContext = pki.client { pins = pki.pins }

    fun trusted(pki: TestTls): TlsContext = pki.client
}

@Suppress("MissingUseCall")
internal fun Spec.mailpit(mode: MailpitMode, chaos: String? = null): Mailpit {
    val pki = runBlocking { TestTls.create() }
    val container = MailpitContainer(mode, chaos, pki)
    if (isDockerAvailable) install(TestContainerSpecExtension(container))
    return Mailpit(container, pki)
}
