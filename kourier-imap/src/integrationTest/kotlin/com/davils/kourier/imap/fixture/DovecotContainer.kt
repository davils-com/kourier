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

package com.davils.kourier.imap.fixture

import com.davils.kourier.testing.tls.TestTls
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.images.builder.Transferable
import org.testcontainers.utility.DockerImageName

private const val IMAGE: String =
    "dovecot/dovecot:2.4.5@sha256:9d18926dae1304cc7daff288c62bb85dbb438375bfa52ee025c47d6eed1863bd"
private const val IMAP_PORT: Int = 31_143
private const val IMAPS_PORT: Int = 31_993
private const val CONFIG: String = "/etc/dovecot/conf.d/zz-kourier.conf"
private const val READY: String = ".*starting up.*"
private const val CERTIFICATE_FILE: String = "/etc/dovecot/kourier.pem"
private const val KEY_FILE: String = "/etc/dovecot/kourier.key"
private const val READABLE: Int = 0x1A4
private val CERTIFICATE: List<String> =
    listOf("ssl_server_cert_file = $CERTIFICATE_FILE", "ssl_server_key_file = $KEY_FILE")
private val SPECIAL_USES: List<String> = listOf("Drafts", "Sent", "Trash")
private val MAILBOXES: List<String> = buildList {
    add("namespace inbox {")
    SPECIAL_USES.forEach { name -> addAll(specialUse(name)) }
    add("}")
}

private fun specialUse(name: String): List<String> =
    listOf("  mailbox $name {", "    special_use = \\$name", "    auto = subscribe", "  }")

internal class DovecotContainer(
    mode: DovecotMode,
    pki: TestTls,
) : GenericContainer<DovecotContainer>(DockerImageName.parse(IMAGE)) {
    val imapPort: Int get() = getMappedPort(IMAP_PORT)

    val imapsPort: Int get() = getMappedPort(IMAPS_PORT)

    init {
        withExposedPorts(IMAP_PORT, IMAPS_PORT)
        withEnv("USER_PASSWORD", DOVECOT_PASSWORD)
        val lines = buildList {
            addAll(MAILBOXES)
            addAll(CERTIFICATE)
            addAll(mode.settings)
        }
        val settings = lines.joinToString(separator = "\n", postfix = "\n")
        withCopyToContainer(Transferable.of(settings), CONFIG)
        withCopyToContainer(Transferable.of(pki.certificatePem, READABLE), CERTIFICATE_FILE)
        withCopyToContainer(Transferable.of(pki.privateKeyPem, READABLE), KEY_FILE)
        waitingFor(Wait.forLogMessage(READY, 1))
    }

    fun kick() {
        execInContainer("doveadm", "kick", DOVECOT_USER)
    }
}
