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

package com.davils.kourier.smtp.builder

import com.davils.konnect.core.port.Port
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kourier.core.security.MailSecurity
import com.davils.krypt.tls.TlsContext

/**
 * Configures the SMTP server: its host, port, protection and TLS context. The port defaults to 587 for STARTTLS, 465
 * for implicit TLS and 25 without TLS.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class SmtpServerBuilder internal constructor() : ValidatingBuilder<SmtpServer>() {
    override val subject: String get() = "smtp server"

    /**
     * The host name or IP address of the server; required.
     *
     * @since 1.0.0
     */
    public var host: String? = null

    /**
     * The port of the server; the default port of [security] if not set.
     *
     * @since 1.0.0
     */
    public var port: Port? = null

    /**
     * How the connection is protected.
     *
     * @since 1.0.0
     */
    public var security: MailSecurity = MailSecurity.StartTls

    /**
     * The TLS context of the client; required unless [security] is
     * [com.davils.kourier.core.security.MailSecurity.None]. Build one with [com.davils.kourier.core.security.mailTls].
     *
     * @since 1.0.0
     */
    public var tls: TlsContext? = null

    /**
     * The host name the client announces with EHLO.
     *
     * @since 1.0.0
     */
    public var heloName: String = DEFAULT_HELO_NAME

    override fun assemble(): SmtpServer = SmtpServer(this)

    /**
     * The defaults of the builder.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default for heloName: `localhost`.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_HELO_NAME: String = "localhost"
    }
}
