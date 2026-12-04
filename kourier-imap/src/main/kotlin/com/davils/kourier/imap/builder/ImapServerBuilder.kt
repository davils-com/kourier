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

package com.davils.kourier.imap.builder

import com.davils.konnect.core.port.Port
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kourier.core.security.MailSecurity
import com.davils.krypt.tls.TlsContext

/**
 * Configures the IMAP server: its host, port, protection and TLS context. The port defaults to 993 for implicit TLS and
 * 143 otherwise.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ImapServerBuilder internal constructor() : ValidatingBuilder<ImapServer>() {
    override val subject: String get() = "imap server"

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
    public var security: MailSecurity = MailSecurity.Implicit

    /**
     * The TLS context of the client; required unless [security] is
     * [com.davils.kourier.core.security.MailSecurity.None]. Build one with [com.davils.kourier.core.security.mailTls].
     *
     * @since 1.0.0
     */
    public var tls: TlsContext? = null

    override fun assemble(): ImapServer = ImapServer(this)
}
