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

package com.davils.kourier.imap.builder

import com.davils.konnect.core.port.Port
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.validation.checkHost
import com.davils.kourier.core.validation.checkTls
import com.davils.kourier.imap.ImapViolationCodes
import com.davils.krypt.tls.TlsContext

/**
 * The IMAP server a client reads from, built by [ImapServerBuilder].
 *
 * @since 1.0.0
 */
public class ImapServer internal constructor(builder: ImapServerBuilder) : Validatable {
    private val declaredHost: String? = builder.host

    /**
     * The host name or IP address of the server; required.
     *
     * @since 1.0.0
     */
    public val host: String = declaredHost.orEmpty()

    /**
     * How the connection is protected.
     *
     * @since 1.0.0
     */
    public val security: MailSecurity = builder.security

    /**
     * The port of the server; the default port of [security] if not set.
     *
     * @since 1.0.0
     */
    public val port: Port = builder.port ?: ImapPorts.defaultOf(security)

    /**
     * The TLS context of the client; required unless [security] is
     * [com.davils.kourier.core.security.MailSecurity.None]. Build one with [com.davils.kourier.core.security.mailTls].
     *
     * @since 1.0.0
     */
    public val tls: TlsContext? = builder.tls

    override fun ValidationScope.validate() {
        checkHost(::host, declaredHost, ImapViolations.CODES)
        checkTls(property = ::tls, tls = tls, security = security, codes = ImapViolations.CODES)
        if (security != MailSecurity.None) return
        warn(::security, "reads mail and its content without encryption", ImapViolationCodes.PLAINTEXT)
    }

    override fun toString(): String = "ImapServer($host:$port, security=$security, tls=${tlsName()})"

    private fun tlsName(): String = tls?.let { CONFIGURED } ?: NONE

    private companion object {
        private const val NONE: String = "none"
        private const val CONFIGURED: String = "configured"
    }
}
