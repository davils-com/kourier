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

package com.davils.kourier.core.security

import com.davils.krypt.primitive.Crypto
import com.davils.krypt.tls.NamedGroup
import com.davils.krypt.tls.TlsConfigurationBuilder
import com.davils.krypt.tls.TlsContext
import com.davils.krypt.tls.TlsRole
import com.davils.krypt.tls.tls
import com.davils.krypt.tls.trust.TrustSettingsBuilder

private val MAIL_GROUPS: List<NamedGroup> = listOf(
    NamedGroup.SecP384r1MlKem1024,
    NamedGroup.X25519MlKem768,
    NamedGroup.SecP256r1MlKem768,
    NamedGroup.X25519,
    NamedGroup.Secp256r1,
    NamedGroup.Secp384r1,
)

/**
 * Builds the TLS context of a mail client that talks to mail servers on the public internet.
 *
 * Unlike the defaults of krypt, it trusts the certificate authorities of the operating system and the JDK and accepts
 * TLS 1.2 besides TLS 1.3, because many mail servers still offer nothing newer. The host name of the server is always
 * verified.
 *
 * [trust] adds trust anchors or pins, and trusts nothing but its own anchors when it sets `isSystemIncluded` to false.
 * [configure] runs last and may narrow every other setting. It must not call `trust` itself: the trust of a
 * configuration is declared once, so a second block is refused as a duplicate.
 *
 * The key exchange prefers the hybrid post-quantum groups and falls back to X25519, P-256 and P-384, which krypt does
 * not offer by default, because TLS 1.2 and many public mail servers know no hybrid group. A session with such a server
 * is protected by a classical key exchange only, so whoever records it could decrypt it with a quantum computer later.
 * Set `namedGroups` in [configure] to the hybrid groups to refuse these servers. A group the crypto policy of [crypto]
 * forbids is never offered.
 *
 * @param crypto the cryptography of krypt.
 * @param trust adjusts the trust settings, which include the authorities of the system.
 * @param configure adjusts everything but the trust.
 * @return the client TLS context.
 * @throws com.davils.kore.core.validation.report.ValidationException if the configuration is invalid.
 * @since 1.0.0
 */
public fun mailTls(
    crypto: Crypto,
    trust: TrustSettingsBuilder.() -> Unit = {},
    configure: TlsConfigurationBuilder.() -> Unit = {},
): TlsContext {
    val configuration = tls(TlsRole.Client, crypto) {
        isTls12Enabled = true
        isHostnameVerified = true
        namedGroups = MAIL_GROUPS
        trust {
            isSystemIncluded = true
            trust()
        }
        configure()
    }
    return TlsContext(configuration)
}
