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

package com.davils.kourier.imap.runtime

import com.davils.kollect.core.health.Health
import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.imap.fixture.ClientSetup
import com.davils.kourier.imap.fixture.RecordingLogger
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.watch.ImapChange
import com.davils.krypt.core.SecretText
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.io.encoding.Base64

private const val USER: String = "kourier"
private const val OLD: String = "0ld-s3cret"
private const val NEW: String = "n3w-s3cret"
private const val ATTEMPTS: Int = 4
private const val CALLS: Int = 5
private const val AUTHENTICATE: String = "AUTHENTICATE"
private val unfetched: ImapFailure =
    ImapFailure.AuthenticationUnavailable("the credentials could not be fetched", isTransient = true)

private fun rotating(vararg secrets: String): CredentialsProvider {
    val pending = ArrayDeque(secrets.toList())
    return CredentialsProvider { MailCredentials.Password(USER, SecretText.of(pending.removeFirst())) }
}

private fun ClientSetup.logins(): List<String> {
    val commands = server.commands.filter { command -> command.startsWith(AUTHENTICATE) }
    val responses = commands.map { command -> Base64.decode(command.substringAfterLast(' ')).decodeToString() }
    return responses.map { response -> response.substringAfterLast('\u0000') }
}

class ImapCredentialsTest : FunSpec({
    context("a provider of the credentials").config(coroutineTestScope = true) {
        test("is asked by every new session, so a rotated password needs no new client") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = rotating(OLD, NEW)
            }

            repeat(times = 2) { setup.client.connect() shouldBe Outcome.Success(Unit) }

            setup.logins() shouldContainExactly listOf(OLD, NEW)
        }

        test("is asked again after the server refused what it handed out") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = rotating(OLD, NEW)
            }
            setup.server.complete(verb = AUTHENTICATE, completion = "NO [AUTHENTICATIONFAILED] wrong")

            val refused = setup.client.mailboxes().shouldBeInstanceOf<ImapResult.Rejected>()
            val listed = setup.client.mailboxes()

            refused.failure.shouldBeInstanceOf<ImapFailure.AuthenticationFailed>()
            listed.shouldBeInstanceOf<ImapResult.Success<*>>()
            setup.logins() shouldContainExactly listOf(OLD, NEW)
        }
    }

    context("credentials that cannot be fetched").config(coroutineTestScope = true) {
        test("fail the operation with a result and never with an exception") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { error("vault said $OLD") }
            }

            setup.client.mailboxes() shouldBe ImapResult.Failed(unfetched, ATTEMPTS)
            setup.server.closings shouldBe ATTEMPTS
        }

        test("contain a token of oauth that never comes") {
            val setup = ClientSetup(this) { credentials = MailCredentials.OAuth2(USER) { awaitCancellation() } }

            val failed = setup.client.mailboxes().shouldBeInstanceOf<ImapResult.Failed>()

            failed.failure shouldBe
                ImapFailure.AuthenticationUnavailable("the credentials were not fetched in time", isTransient = true)
        }

        test("say nothing about the server, so the circuit breaker stays closed") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { error("sealed") }
            }

            repeat(CALLS) { setup.client.mailboxes().shouldBeInstanceOf<ImapResult.Failed>() }

            setup.client.check() shouldBe Health.Up
        }

        test("interrupt a watch instead of ending it") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { error("sealed") }
            }
            val inbox = setup.client.mailbox(ImapMailboxName.INBOX)

            inbox.watch().first() shouldBe ImapChange.Interrupted(unfetched)
        }

        test("never show the secret in a record or a text") {
            val records = RecordingLogger()
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { error("vault said $OLD") }
                logger = records
            }

            val result = setup.client.mailboxes()

            val written = records.entries.map { entry ->
                val event = entry.event
                listOf(event.message, event.fields, event.cause).toString()
            }
            (written + "$result" + "${setup.client}").forEach { text -> text shouldNotContain OLD }
        }
    }

    context("a handshake that is cancelled").config(coroutineTestScope = true) {
        test("closes the connection while the provider is asked") {
            val setup = ClientSetup(this) {
                credentials = null
                credentialsProvider = CredentialsProvider { awaitCancellation() }
            }
            val connecting = backgroundScope.launch { setup.client.connect() }
            testScheduler.runCurrent()

            connecting.cancelAndJoin()

            setup.server.connections shouldBe 1
            setup.server.closings shouldBe 1
        }
    }
})
