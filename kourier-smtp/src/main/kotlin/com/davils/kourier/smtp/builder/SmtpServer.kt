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

package com.davils.kourier.smtp.builder

import com.davils.konnect.core.port.Port
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kourier.core.address.HostNames
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.validation.checkHost
import com.davils.kourier.core.validation.checkTls
import com.davils.kourier.smtp.SmtpViolationCodes
import com.davils.krypt.tls.TlsContext

/**
 * The SMTP server a client sends to, built by [SmtpServerBuilder].
 *
 * @since 1.0.0
 */
public class SmtpServer internal constructor(builder: SmtpServerBuilder) : Validatable {
    private val declaredHost: String? = builder.host

    /**
     * The host name or IP address of the server; required.
     *
     * @since 1.0.0
     */
    public val host: String get() = checkNotNull(declaredHost) { "The configuration was not validated" }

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
    public val port: Port = builder.port ?: SmtpPorts.defaultOf(security)

    /**
     * The TLS context of the client; required unless [security] is
     * [com.davils.kourier.core.security.MailSecurity.None]. Build one with [com.davils.kourier.core.security.mailTls].
     *
     * @since 1.0.0
     */
    public val tls: TlsContext? = builder.tls

    /**
     * The host name the client announces with EHLO.
     *
     * @since 1.0.0
     */
    public val heloName: String = builder.heloName

    override fun ValidationScope.validate() {
        checkHost(::host, declaredHost, SmtpViolations.CODES)
        if (!HostNames.isHostName(heloName)) {
            fail(::heloName, "is not a host name", SmtpViolationCodes.INVALID_HELO_NAME)
        }
        checkTls(property = ::tls, tls = tls, security = security, codes = SmtpViolations.CODES)
        if (security != MailSecurity.None) return
        warn(::security, "sends mail and its content without encryption", SmtpViolationCodes.PLAINTEXT)
    }

    override fun toString(): String =
        "SmtpServer(${declaredHost ?: NO_HOST}:$port, security=$security, tls=${tlsName()}, heloName=$heloName)"

    private fun tlsName(): String = tls?.let { CONFIGURED } ?: NO_TLS

    private companion object {
        private const val NO_HOST: String = "none"
        private const val NO_TLS: String = "none"
        private const val CONFIGURED: String = "configured"
    }
}
