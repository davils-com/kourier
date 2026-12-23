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

package com.davils.kourier.testing.tls

import com.davils.kore.core.outcome.getOrNull
import com.davils.krypt.core.algorithm.KeyType
import com.davils.krypt.keystore.Identities
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.tls.TlsContext
import com.davils.krypt.tls.TlsRole
import com.davils.krypt.tls.tls
import com.davils.krypt.tls.trust.TrustSettingsBuilder
import com.davils.krypt.x509.Certificate
import com.davils.krypt.x509.Certificates
import com.davils.krypt.x509.extension.KeyPurposes
import com.davils.krypt.x509.extension.KeyUsage
import com.davils.krypt.x509.name.GeneralName
import com.davils.krypt.x509.path.PinSet
import com.davils.krypt.x509.path.TrustAnchor
import kotlinx.io.bytestring.ByteString
import java.net.InetAddress
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * A throwaway public key infrastructure for tests: a root authority and a server certificate it issued for local
 * hosts, with a client TLS context that trusts only that root and a server TLS context that presents the certificate.
 *
 * Both contexts keep the default groups of krypt, so they agree only on a hybrid post-quantum key exchange; a peer in a
 * test, such as a server in a container, must offer one as well.
 *
 * Never use it outside tests: the keys live in memory and the root is trusted by nothing else.
 *
 * @property pins the pin of the key of [certificate], for clients that pin the server.
 * @property client the TLS context of a mail client that trusts the root.
 * @property server the TLS context of a mail server that presents [certificate].
 * @property certificate the certificate of the server.
 * @property certificatePem [certificate] in PEM, for a server in a container.
 * @property privateKeyPem the private key of the server in PEM, for a server in a container.
 * @since 1.0.0
 */
public class TestTls private constructor(
    private val crypto: Crypto,
    private val anchor: TrustAnchor,
    public val pins: PinSet,
    public val client: TlsContext,
    public val server: TlsContext,
    public val certificate: Certificate,
    public val certificatePem: String,
    public val privateKeyPem: String,
) {
    /**
     * Returns a client TLS context that trusts the root and is adjusted by [configure], such as with pins.
     *
     * @param configure adjusts the trust settings after the root was added.
     * @return the client TLS context.
     * @since 1.0.0
     */
    public fun client(configure: TrustSettingsBuilder.() -> Unit): TlsContext {
        val configuration = tls(TlsRole.Client, crypto) {
            trust {
                anchors = listOf(anchor)
                configure()
            }
        }
        return TlsContext(configuration)
    }

    /**
     * Creates test PKIs.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val ROOT: String = "Kourier Test Root"
        private const val VALID_DAYS: Int = 30

        /**
         * Creates a root and a server certificate for [hosts] and [addresses].
         *
         * @param crypto the cryptography of krypt.
         * @param hosts the DNS names of the server; `localhost` by default.
         * @param addresses the IP addresses of the server; `127.0.0.1` by default.
         * @return the test PKI.
         * @since 1.0.0
         */
        public suspend fun create(
            crypto: Crypto = Crypto(),
            hosts: List<String> = listOf("localhost"),
            addresses: List<String> = listOf("127.0.0.1"),
        ): TestTls {
            val certificates = Certificates(crypto)
            val now = crypto.environment.clock.now()
            val rootPair = crypto.keys.generate(KeyType.P256)
            val rootSigner = crypto.signatures.signer(rootPair.privateKey)
            val rootKeyIdentifier = certificates.keyIdentifier(rootPair.publicKey)
            val root = certificates.issue(rootSigner) {
                subject { commonName(ROOT) }
                publicKey = rootPair.publicKey
                notBefore = now - 1.hours
                notAfter = now + VALID_DAYS.days
                extensions {
                    basicConstraints(isCa = true)
                    keyUsage(setOf(KeyUsage.KeyCertSign, KeyUsage.CrlSign))
                    subjectKeyIdentifier(rootKeyIdentifier)
                }
            }
            val serverPair = crypto.keys.generate(KeyType.P256)
            val names = hosts.map { host -> GeneralName.Dns(host) } + addresses.map(::ipOf)
            val leaf = certificates.issue(rootSigner) {
                subject { commonName(hosts.firstOrNull() ?: ROOT) }
                issuer = root.subject
                publicKey = serverPair.publicKey
                notBefore = now - 1.hours
                notAfter = now + VALID_DAYS.days
                extensions {
                    basicConstraints(isCa = false)
                    keyUsage(setOf(KeyUsage.DigitalSignature))
                    extendedKeyUsage(listOf(KeyPurposes.ServerAuth))
                    subjectAlternativeNames(names)
                    authorityKeyIdentifier(rootKeyIdentifier)
                }
            }
            val identity = Identities(crypto).of(serverPair.privateKey, listOf(leaf, root))
            val serverIdentity = checkNotNull(identity.getOrNull()) { "The test key does not fit its certificate" }
            val anchor = TrustAnchor.of(root)
            val client = TlsContext(tls(TlsRole.Client, crypto) { trust { anchors = listOf(anchor) } })
            val server = TlsContext(
                tls(TlsRole.Server, crypto) {
                    identities = listOf(serverIdentity)
                    trust { anchors = listOf(anchor) }
                },
            )
            return TestTls(
                crypto = crypto,
                anchor = anchor,
                pins = PinSet.of(crypto, listOf(leaf)),
                client = client,
                server = server,
                certificate = leaf,
                certificatePem = certificates.encodePem(leaf) + certificates.encodePem(root),
                privateKeyPem = crypto.keys.encodePem(serverPair.privateKey),
            )
        }

        private fun ipOf(address: String): GeneralName {
            val bytes = InetAddress.getByName(address).address
            return GeneralName.IpAddress(ByteString(bytes))
        }
    }
}
