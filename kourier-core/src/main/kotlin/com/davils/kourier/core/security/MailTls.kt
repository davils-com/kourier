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
import com.davils.krypt.tls.TlsConfigurationBuilder
import com.davils.krypt.tls.TlsContext
import com.davils.krypt.tls.TlsRole
import com.davils.krypt.tls.tls

/**
 * Builds the TLS context of a mail client that talks to mail servers on the public internet.
 *
 * Unlike the defaults of krypt, it trusts the certificate authorities of the operating system and the JDK and accepts
 * TLS 1.2 besides TLS 1.3, because many mail servers still offer nothing newer. The host name of the server is always
 * verified. [configure] runs last and may narrow these settings, such as with trust anchors or pins of its own.
 *
 * @param crypto the cryptography of krypt.
 * @param configure adjusts the configuration.
 * @return the client TLS context.
 * @throws com.davils.kore.core.validation.report.ValidationException if the configuration is invalid.
 * @since 1.0.0
 */
public fun mailTls(crypto: Crypto, configure: TlsConfigurationBuilder.() -> Unit = {}): TlsContext {
    val configuration = tls(TlsRole.Client, crypto) {
        isTls12Enabled = true
        isHostnameVerified = true
        trust { isSystemIncluded = true }
        configure()
    }
    return TlsContext(configuration)
}
