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

import com.davils.kontinuity.policy.resilience
import com.davils.kontinuity.retry.retry
import com.davils.kore.core.size.kibibytes
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.security.mailTls
import com.davils.kourier.imap.fixture.DOVECOT_USER
import com.davils.kourier.imap.fixture.DovecotMode
import com.davils.kourier.imap.fixture.ImapTarget
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.freshMailbox
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.fixture.uniqueName
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.watch.ImapChange
import com.davils.kourier.testing.imap.testImapMessage
import com.davils.krypt.core.SecretText
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val LARGE: Int = 8192
private const val PARALLEL: Int = 4

private val large: ByteString = testImapMessage { attach("big.bin", ByteString(ByteArray(LARGE))) }

class ImapEdgeCasesTest : FunSpec({
    val dovecot = dovecot()

    val minimal = dovecot(DovecotMode.Minimal)

    val insecure = dovecot(DovecotMode.Insecure)

    context("empty requests").config(enabledIf = { isDockerAvailable }) {
        test("touch nothing on the server") {
            imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                val other = client.freshMailbox()
                val validity = checkNotNull(mailbox.status().valueOrNull).uidValidity
                val empty = ImapMessageSet(validity, emptyList())

                val summaries = mailbox.summaries(empty).valueOrNull
                summaries.orEmpty().shouldBeEmpty()
                mailbox.addFlags(empty, setOf(ImapFlag.SEEN)).shouldBeInstanceOf<ImapResult.Success<Unit>>()
                mailbox.removeFlags(empty, emptySet()).shouldBeInstanceOf<ImapResult.Success<Unit>>()
                mailbox.copy(empty, other.name).valueOrNull?.target shouldBe null
                mailbox.move(empty, other.name).valueOrNull?.target shouldBe null
                mailbox.delete(empty).shouldBeInstanceOf<ImapResult.Success<Unit>>()
                mailbox.toString() shouldContain mailbox.name.value
            }
        }

        test("report a mailbox that does not exist when it is searched") {
            val result = imap(dovecot.implicit()) { client -> client.mailbox(uniqueName("missing")).search { } }

            result
                .shouldBeInstanceOf<ImapResult.Rejected>()
                .failure
                .shouldBeInstanceOf<ImapFailure.MailboxNotFound>()
        }
    }

    context("configuration").config(enabledIf = { isDockerAvailable }) {
        test("uses the resilience it is given and drains once") {
            val single = resilience("imap") { retry(retry("imap") { maxAttempts = 1 }) }

            imap(dovecot.implicit(), configure = { resilience = single }) { client ->
                client.mailboxes().shouldBeInstanceOf<ImapResult.Success<*>>()
                client.drain(1.seconds) shouldBe true
                client.drain(1.seconds) shouldBe true
            }
        }

        test("refuses a token the server cannot take") {
            val token = MailCredentials.OAuth2(DOVECOT_USER) { SecretText.of("token") }

            val result = imap(dovecot.implicit(), configure = { credentials = token }) { client -> client.mailboxes() }

            result
                .shouldBeInstanceOf<ImapResult.Rejected>()
                .failure
                .shouldBeInstanceOf<ImapFailure.AuthenticationUnavailable>()
        }

        test("refuses a server without starttls") {
            val target = insecure.startTls { _ -> mailTls(Crypto()) }

            val result = imap(target) { client -> client.mailboxes() }

            result.shouldBeInstanceOf<ImapResult.Rejected>().failure shouldBe ImapFailure.TlsUnavailable
        }
    }

    context("a server without unselect and with an append limit").config(enabledIf = { isDockerAvailable }) {
        test("deletes the mailbox it has selected") {
            imap(minimal.implicit()) { client ->
                val mailbox = client.freshMailbox()
                mailbox.search { }

                client.delete(mailbox.name).shouldBeInstanceOf<ImapResult.Success<Unit>>()
            }
        }

        test("refuses a message beyond the limit before sending it") {
            imap(minimal.implicit()) { client ->
                val mailbox = client.freshMailbox()

                val refused = mailbox.append(large).shouldBeInstanceOf<ImapResult.Rejected>()
                refused.failure shouldBe ImapFailure.MessageTooLarge(
                    size = large.size.toLong(),
                    limit = 4.kibibytes.bytes,
                )
                mailbox.append(testImapMessage()).shouldBeInstanceOf<ImapResult.Success<*>>()
            }
        }
    }

    context("the pool").config(enabledIf = { isDockerAvailable }) {
        test("prefers a session that selected the mailbox and replaces old ones") {
            imap(
                dovecot.implicit(),
                configure = {
                    pool {
                        maxSessions = 2
                        maxLifetime = 400.milliseconds
                    }
                },
            ) { client ->
                val first = client.freshMailbox()
                val second = client.freshMailbox()
                val mailboxes = listOf(first, second)
                coroutineScope {
                    List(PARALLEL) { index -> async { mailboxes[index % mailboxes.size].search { } } }.awaitAll()
                }
                client.mailboxes()
                first.search { }
                delay(600.milliseconds)
                second.search { }.shouldBeInstanceOf<ImapResult.Success<*>>()
            }
        }

        test("evicts sessions that outlived their lifetime") {
            imap(
                dovecot.implicit(),
                configure = {
                    pool {
                        maxLifetime = 200.milliseconds
                        idleTimeout = 2.seconds
                    }
                },
            ) { client ->
                client.mailboxes()
                delay(1500.milliseconds)
                client.mailboxes().shouldBeInstanceOf<ImapResult.Success<*>>()
            }
        }

        test("abandons a session whose operation was cancelled") {
            imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                val ref = checkNotNull(checkNotNull(mailbox.append(large).valueOrNull).ref)
                repeat(times = 3) { withTimeoutOrNull(1.milliseconds) { mailbox.raw(ref) } }

                mailbox.raw(ref).shouldBeInstanceOf<ImapResult.Success<*>>()
            }
        }
    }

    context("selections").config(enabledIf = { isDockerAvailable }) {
        test("are left before their mailbox is deleted") {
            imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                mailbox.append(testImapMessage())
                val all = checkNotNull(mailbox.search { }.valueOrNull)

                mailbox.addFlags(all, emptySet()).shouldBeInstanceOf<ImapResult.Success<Unit>>()
                client.delete(mailbox.name).shouldBeInstanceOf<ImapResult.Success<Unit>>()
            }
        }
    }

    context("watches of a closed client").config(enabledIf = { isDockerAvailable }) {
        test("end at once after a drain") {
            val changes = imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                client.drain(1.seconds)
                mailbox.watch().toList()
            }

            changes.shouldBeEmpty()
        }
    }

    context("a watch of an unreachable server") {
        test("keeps trying with a growing delay") {
            val target = ImapTarget(port = 1, security = MailSecurity.Implicit)

            val changes = imap(target, configure = { watch { reconnectDelay = 10.milliseconds } }) { client ->
                val watch = client.mailbox(uniqueName("away")).watch()
                watch.take(PARALLEL).toList()
            }

            changes.forEach { change -> change.shouldBeInstanceOf<ImapChange.Interrupted>() }
        }
    }

    context("an unreachable plaintext server") {
        test("is never asked for credentials") {
            val target = ImapTarget(port = 1, security = MailSecurity.None, tls = null)

            imap(target, configure = { credentials = null }) { client -> client.mailboxes() }
                .shouldBeInstanceOf<ImapResult.Failed>()
        }
    }
})
