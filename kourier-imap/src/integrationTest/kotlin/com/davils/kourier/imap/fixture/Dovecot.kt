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

package com.davils.kourier.imap.fixture

import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.testing.tls.TestTls
import com.davils.krypt.tls.TlsContext
import io.kotest.core.extensions.install
import io.kotest.core.spec.Spec
import io.kotest.extensions.testcontainers.TestContainerSpecExtension
import kotlinx.coroutines.runBlocking

internal class Dovecot(private val container: DovecotContainer, private val pki: TestTls) {
    fun kick() {
        container.kick()
    }

    fun implicit(tls: (TestTls?) -> TlsContext = ::pinned): ImapTarget = ImapTarget(
        port = container.imapsPort,
        security = MailSecurity.Implicit,
        pki = pki,
        tls = tls,
    )

    fun startTls(tls: (TestTls?) -> TlsContext = ::pinned): ImapTarget = ImapTarget(
        port = container.imapPort,
        security = MailSecurity.StartTls,
        pki = pki,
        tls = tls,
    )

    fun plain(): ImapTarget = ImapTarget(port = container.imapPort, security = MailSecurity.None, tls = null)

    @Suppress("CanBeNonNullable")
    fun pinned(pki: TestTls?): TlsContext {
        val owned = checkNotNull(pki) { "The target has no test PKI" }
        return owned.client { pins = owned.pins }
    }

    @Suppress("CanBeNonNullable")
    fun trusted(pki: TestTls?): TlsContext = checkNotNull(pki) { "The target has no test PKI" }.client
}

@Suppress("MissingUseCall")
internal fun Spec.dovecot(mode: DovecotMode = DovecotMode.Standard): Dovecot {
    val pki = runBlocking { TestTls.create() }
    val container = DovecotContainer(mode, pki)
    if (isDockerAvailable) install(TestContainerSpecExtension(container))
    return Dovecot(container, pki)
}
