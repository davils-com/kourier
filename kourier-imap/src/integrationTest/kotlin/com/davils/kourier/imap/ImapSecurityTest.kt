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

package com.davils.kourier.imap

import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.mailTls
import com.davils.kourier.imap.fixture.DOVECOT_USER
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.krypt.core.SecretText
import com.davils.krypt.primitive.Crypto
import com.davils.krypt.x509.path.PinSet
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.io.bytestring.ByteString

private const val PIN_BYTES: Int = 32

class ImapSecurityTest : FunSpec({
    val dovecot = dovecot()

    context("a trusted server").config(enabledIf = { isDockerAvailable }) {
        test("is reached over implicit tls with a pinned certificate") {
            imap(dovecot.implicit()) { client -> client.mailboxes() }.shouldBeInstanceOf<ImapResult.Success<*>>()
        }

        test("is reached over starttls with a certificate from pem") {
            val result = imap(dovecot.startTls(dovecot::trusted)) { client -> client.mailboxes() }

            result.shouldBeInstanceOf<ImapResult.Success<*>>()
        }
    }

    context("a refused connection").config(enabledIf = { isDockerAvailable }) {
        test("reports a certificate that is not pinned") {
            val stranger = PinSet(setOf(ByteString(ByteArray(PIN_BYTES))))
            val target = dovecot.implicit { pki -> checkNotNull(pki).client { pins = stranger } }

            val result = imap(target) { client -> client.mailboxes() }

            result.shouldBeInstanceOf<ImapResult.Rejected>().failure.shouldBeInstanceOf<ImapFailure.TlsFailed>()
        }

        test("reports a certificate the system does not trust after starttls") {
            val result = imap(dovecot.startTls { _ -> mailTls(Crypto()) }) { client -> client.mailboxes() }

            result.shouldBeInstanceOf<ImapResult.Rejected>().failure.shouldBeInstanceOf<ImapFailure.TlsFailed>()
        }

        test("reports a wrong password once") {
            val wrong = MailCredentials.Password(DOVECOT_USER, SecretText.of("wrong"))

            val result = imap(dovecot.implicit(), configure = { credentials = wrong }) { client -> client.mailboxes() }

            val rejected = result.shouldBeInstanceOf<ImapResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<ImapFailure.AuthenticationFailed>()
            rejected.attempts shouldBe 1
        }

        test("reports a server that needs credentials nobody configured") {
            val result = imap(dovecot.plain(), configure = { credentials = null }) { client -> client.mailboxes() }

            val rejected = result.shouldBeInstanceOf<ImapResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<ImapFailure.AuthenticationUnavailable>()
        }
    }
})
