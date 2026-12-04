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

package com.davils.kourier.smtp.fixture

import com.davils.kourier.testing.tls.TestTls
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.images.builder.Transferable
import org.testcontainers.utility.DockerImageName
import java.security.MessageDigest
import kotlin.io.encoding.Base64

private const val IMAGE: String =
    "axllent/mailpit:v1.33.0@sha256:9b3a463be15354c0f0eba91697d80e3e0d8a5623ef0e627cacc836bc17fd5231"
private const val SMTP_PORT: Int = 1025
private const val API_PORT: Int = 8025
private const val AUTH_FILE: String = "/tmp/smtp.htpasswd"
private const val CERTIFICATE_FILE: String = "/tmp/smtp.pem"
private const val KEY_FILE: String = "/tmp/smtp.key"
private const val LEGACY_HTPASSWD_DIGEST: String = "SHA-1"

internal class MailpitContainer(
    mode: MailpitMode,
    chaos: String?,
    private val pki: TestTls,
) : GenericContainer<MailpitContainer>(DockerImageName.parse(IMAGE)) {
    val smtpPort: Int get() = getMappedPort(SMTP_PORT)

    val apiPort: Int get() = getMappedPort(API_PORT)

    init {
        withExposedPorts(SMTP_PORT, API_PORT)
        withEnv("MP_DISABLE_VERSION_CHECK", "true")
        settingsOf(mode).forEach { (name, value) -> withEnv(name, value) }
        chaos?.let { triggers -> withEnv("MP_CHAOS_TRIGGERS", triggers) }
        waitingFor(Wait.forHttp("/readyz").forPort(API_PORT))
    }

    private fun settingsOf(mode: MailpitMode): Map<String, String> = when (mode) {
        MailpitMode.StartTls -> tls() + ("MP_SMTP_REQUIRE_STARTTLS" to "true")
        MailpitMode.Implicit -> tls() + ("MP_SMTP_REQUIRE_TLS" to "true")
        MailpitMode.Plain -> mapOf("MP_SMTP_AUTH_ALLOW_INSECURE" to "true")
    }

    private fun tls(): Map<String, String> {
        withCopyToContainer(Transferable.of(htpasswd()), AUTH_FILE)
        withCopyToContainer(Transferable.of(pki.certificatePem), CERTIFICATE_FILE)
        withCopyToContainer(Transferable.of(pki.privateKeyPem), KEY_FILE)
        return mapOf(
            "MP_SMTP_TLS_CERT" to CERTIFICATE_FILE,
            "MP_SMTP_TLS_KEY" to KEY_FILE,
            "MP_SMTP_AUTH_FILE" to AUTH_FILE,
        )
    }

    private fun htpasswd(): String {
        val digest = MessageDigest.getInstance(LEGACY_HTPASSWD_DIGEST).digest(MAILPIT_PASSWORD.toByteArray())
        return "$MAILPIT_USER:{SHA}${Base64.encode(digest)}\n"
    }
}
