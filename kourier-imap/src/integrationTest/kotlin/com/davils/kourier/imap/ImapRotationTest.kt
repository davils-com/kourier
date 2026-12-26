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

import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.mailTls
import com.davils.kourier.imap.fixture.DOVECOT_PASSWORD
import com.davils.kourier.imap.fixture.DOVECOT_USER
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.krypt.core.SecretText
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private val success: Outcome<Unit, ImapFailure> = Outcome.Success(Unit)

private fun passwords(vararg secrets: String): CredentialsProvider {
    val pending = ArrayDeque(secrets.toList())
    return CredentialsProvider { MailCredentials.Password(DOVECOT_USER, SecretText.of(pending.removeFirst())) }
}

private fun failureOf(outcome: Outcome<Unit, ImapFailure>): ImapFailure =
    outcome.shouldBeInstanceOf<Outcome.Failure<ImapFailure>>().failure

class ImapRotationTest : FunSpec({
    val dovecot = dovecot()

    context("connecting").config(enabledIf = { isDockerAvailable }) {
        test("proves the connection and the credentials") {
            imap(dovecot.implicit()) { client -> client.connect() } shouldBe success
        }

        test("reports a wrong password") {
            val outcome = imap(dovecot.implicit(), configure = {
                credentials = null
                credentialsProvider = passwords("wrong")
            }) { client -> client.connect() }

            failureOf(outcome).shouldBeInstanceOf<ImapFailure.AuthenticationFailed>()
        }
    }

    context("a rotated password").config(enabledIf = { isDockerAvailable }) {
        test("is used by the next session of the same client") {
            val results = imap(dovecot.implicit(), configure = {
                credentials = null
                credentialsProvider = passwords("outdated", DOVECOT_PASSWORD)
            }) { client -> List(2) { client.mailboxes() } }

            val rejected = results.first().shouldBeInstanceOf<ImapResult.Rejected>()
            rejected.failure.shouldBeInstanceOf<ImapFailure.AuthenticationFailed>()
            results.last().shouldBeInstanceOf<ImapResult.Success<*>>()
        }

        test("that cannot be fetched at first is waited for") {
            val source = passwords(DOVECOT_PASSWORD)
            val outages = ArrayDeque(listOf("the vault is sealed"))

            val result = imap(dovecot.implicit(), configure = {
                credentials = null
                credentialsProvider = CredentialsProvider {
                    outages.removeFirstOrNull()?.let { outage -> error(outage) }
                    source.credentials()
                }
            }) { client -> client.mailboxes() }

            result.shouldBeInstanceOf<ImapResult.Success<*>>()
        }
    }

    context("a rotated trust").config(enabledIf = { isDockerAvailable }) {
        test("is used by the next session of the same client") {
            val tls = mailTls(Crypto())
            val target = dovecot.implicit { _ -> tls }
            val trusted = dovecot.trusted(target.pki).configuration
            val anchors = trusted.trust.anchors

            val outcomes = imap(target) { client ->
                val refused = client.connect()
                tls.rotate(anchors = anchors)
                listOf(refused, client.connect())
            }

            failureOf(outcomes.first()).shouldBeInstanceOf<ImapFailure.TlsFailed>()
            outcomes.last() shouldBe success
        }
    }
})
