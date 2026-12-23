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

package com.davils.kourier.core.security

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kourier.core.transport.MailEndpoint
import com.davils.kourier.core.transport.SocketTransport
import com.davils.kourier.core.transport.fixture.LoopbackServer
import com.davils.kourier.core.transport.fixture.send
import com.davils.kourier.testing.tls.TestTls
import com.davils.krypt.core.environment
import com.davils.krypt.core.policy.CryptoPolicy
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.tls.NamedGroup
import com.davils.krypt.tls.TlsContext
import com.davils.krypt.tls.TlsVersion
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.io.IOException
import java.net.Socket
import javax.net.ssl.SSLSocket
import kotlin.time.Duration.Companion.seconds

private const val HOST: String = "localhost"
private const val MAX_LINE: Int = 1024

private val hybrid: List<NamedGroup> =
    listOf(NamedGroup.SecP384r1MlKem1024, NamedGroup.X25519MlKem768, NamedGroup.SecP256r1MlKem768)

private val classical: List<NamedGroup> = listOf(NamedGroup.X25519, NamedGroup.Secp256r1, NamedGroup.Secp384r1)

private fun TestTls.mailClient(): TlsContext {
    val trusted = client.configuration.trust.anchors
    return mailTls(crypto = Crypto(), trust = { anchors = trusted })
}

private fun greet(socket: Socket, version: TlsVersion, group: NamedGroup) {
    val secured = socket as SSLSocket
    val parameters = secured.sslParameters
    parameters.protocols = arrayOf(version.protocolName)
    parameters.namedGroups = arrayOf(group.groupName)
    secured.sslParameters = parameters
    secured.send("${version.protocolName} ${group.groupName}\r\n")
}

private suspend fun TestTls.greetingOf(client: TlsContext, version: TlsVersion, group: NamedGroup): String? {
    val sockets = server.sslContext.serverSocketFactory
    return LoopbackServer(sockets) { socket -> greet(socket, version, group) }.use { server ->
        val endpoint = MailEndpoint(host = HOST, port = server.port, security = MailSecurity.Implicit, tls = client)
        val connection = SocketTransport(endpoint, connectTimeout = 5.seconds).connect()
        val line = connection.readLine(5.seconds, MAX_LINE)
        connection.close()
        line?.decodeToString()
    }
}

class MailTlsTest : FunSpec({
    context("the settings for public mail servers") {
        test("prefer the hybrid groups and name the classical ones after them") {
            mailTls(Crypto()).configuration.namedGroups shouldContainExactly hybrid + classical
        }

        test("offer the groups of the provider in the same order") {
            val context = mailTls(Crypto())
            val offered = (hybrid + classical).filter { group -> group in context.capabilities.namedGroups }

            context.parameters(HOST).namedGroups.toList() shouldContainExactly offered.map { group -> group.groupName }
        }

        test("accept tls 1.2 besides tls 1.3 and verify the host name") {
            val configuration = mailTls(Crypto()).configuration

            configuration.versions shouldContainExactly listOf(TlsVersion.Tls13, TlsVersion.Tls12)
            configuration.isHostnameVerified shouldBe true
            configuration.trust.isSystemIncluded shouldBe true
        }

        test("leave the last word to the caller") {
            val context = mailTls(Crypto()) { namedGroups = hybrid }

            context.configuration.namedGroups shouldContainExactly hybrid
        }

        test("take trust anchors and pins of the caller besides the authorities of the system") {
            val pki = TestTls.create()
            val trusted = pki.client.configuration.trust.anchors
            val context = mailTls(
                crypto = Crypto(),
                trust = {
                    anchors = trusted
                    pins = pki.pins
                },
            )

            context.configuration.trust.anchors shouldContainExactly trusted
            context.configuration.trust.pins shouldBe pki.pins
            context.configuration.trust.isSystemIncluded shouldBe true
        }

        test("trust only the anchors of the caller when the system is left out") {
            val pki = TestTls.create()
            val private = mailTls(
                crypto = Crypto(),
                trust = {
                    isSystemIncluded = false
                    anchors = pki.client.configuration.trust.anchors
                },
            )

            private.configuration.trust.isSystemIncluded shouldBe false
            pki.greetingOf(private, TlsVersion.Tls13, NamedGroup.X25519) shouldBe "TLSv1.3 x25519"
        }

        test("refuse a second trust block") {
            shouldThrow<ValidationException> { mailTls(Crypto()) { trust { isSystemIncluded = true } } }
        }

        test("never offer a group the crypto policy forbids") {
            val crypto = Crypto(environment { policy = CryptoPolicy.PostQuantum })

            mailTls(crypto).configuration.namedGroups shouldContainExactly hybrid
        }
    }

    context("the groups") {
        classical.forEach { group ->
            test("reach a server that knows only ${group.groupName}") {
                val pki = TestTls.create()
                val client = pki.mailClient()

                pki.greetingOf(client, TlsVersion.Tls13, group) shouldBe "TLSv1.3 ${group.groupName}"
            }
        }

        test("reach a server that speaks only tls 1.2, which has no hybrid group") {
            val pki = TestTls.create()
            val client = pki.mailClient()

            pki.greetingOf(client, TlsVersion.Tls12, NamedGroup.Secp256r1) shouldBe "TLSv1.2 secp256r1"
        }

        test("reach a server that knows only a hybrid group") {
            val pki = TestTls.create()
            val client = pki.mailClient()

            pki.greetingOf(client, TlsVersion.Tls13, NamedGroup.X25519MlKem768) shouldBe "TLSv1.3 X25519MLKEM768"
        }

        test("are needed, because the defaults of krypt refuse a server with classical groups") {
            val pki = TestTls.create()

            shouldThrow<IOException> { pki.greetingOf(pki.client, TlsVersion.Tls13, NamedGroup.X25519) }
        }
    }
})
