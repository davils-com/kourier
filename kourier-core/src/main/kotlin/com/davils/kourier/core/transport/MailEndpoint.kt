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

package com.davils.kourier.core.transport

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.security.MailSecurity
import com.davils.krypt.tls.TlsContext

/**
 * Where a mail connection goes and how it is protected.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @property host the host name or IP address of the server.
 * @property port the port of the server.
 * @property security how the connection is protected.
 * @property tls the TLS context of the client; required unless [security] is [MailSecurity.None].
 * @since 1.0.0
 */
@DavilsInternal
public class MailEndpoint(
    public val host: String,
    public val port: Int,
    public val security: MailSecurity,
    public val tls: TlsContext?,
) {
    /**
     * Renders the host, the port and the security; the TLS context is never rendered.
     *
     * @return the rendered endpoint.
     * @since 1.0.0
     */
    override fun toString(): String = "MailEndpoint($host:$port, $security)"
}
