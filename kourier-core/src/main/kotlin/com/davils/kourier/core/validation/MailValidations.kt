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

package com.davils.kourier.core.validation

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kourier.core.address.HostNames
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
import com.davils.krypt.tls.TlsContext
import kotlin.reflect.KProperty

private const val FORBIDDEN: String = "\r\n\u0000"

/**
 * Fails [property] unless [host] is a DNS name or an IP address; the host is never quoted.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @param property the property that holds the host.
 * @param host the host, or null if none was set.
 * @param codes the violation codes of the calling module.
 * @since 1.0.0
 */
@DavilsInternal
public fun ValidationScope.checkHost(property: KProperty<*>, host: String?, codes: MailViolations) {
    if (host == null) {
        fail(property, "is required", ViolationCode.REQUIRED)
        return
    }
    if (HostNames.isHostName(host)) return
    fail(property, "is not a host name or an IP address", codes.invalidHost)
}

/**
 * Fails [property] if a connection with [security] needs TLS and [tls] is null.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @param property the property that holds the TLS context.
 * @param tls the TLS context, or null if none was set.
 * @param security how the connection is protected.
 * @param codes the violation codes of the calling module.
 * @since 1.0.0
 */
@DavilsInternal
public fun ValidationScope.checkTls(
    property: KProperty<*>,
    tls: TlsContext?,
    security: MailSecurity,
    codes: MailViolations,
) {
    if (tls != null || security == MailSecurity.None) return
    fail(property, "is required unless the connection stays without encryption", codes.missingTls)
}

/**
 * Fails [property] if [credentials] have a user name that is blank or not a single line, a blank or destroyed
 * password, or would be sent without TLS.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @param property the property that holds the credentials.
 * @param credentials the credentials.
 * @param security how the connection is protected, or null if unknown.
 * @param codes the violation codes of the calling module.
 * @since 1.0.0
 */
@DavilsInternal
public fun ValidationScope.checkCredentials(
    property: KProperty<*>,
    credentials: MailCredentials,
    security: MailSecurity?,
    codes: MailViolations,
) {
    if (!isUsable(credentials)) {
        fail(property, "need a single line user name and a password", codes.invalidCredentials)
    }
    if (security != MailSecurity.None) return
    fail(property, "are never sent without TLS", codes.insecureCredentials)
}

private fun isUsable(credentials: MailCredentials): Boolean {
    val username = credentials.username
    val isSingleLine = username.isNotBlank() && username.none { character -> character in FORBIDDEN }
    val secret = (credentials as? MailCredentials.Password ?: return isSingleLine).password
    return isSingleLine && !secret.isDestroyed && !secret.reveal { characters -> characters.all(Char::isWhitespace) }
}
