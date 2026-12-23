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

import com.davils.kourier.imap.fixture.DovecotMode
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.freshMailbox
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.fixture.uniqueName
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.watch.ImapChange
import com.davils.kourier.testing.imap.testImapMessage
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val SETTLE = 1500.milliseconds
private val STEP = 700.milliseconds
private val PATIENCE = 30.seconds
private const val IDLE_CHANGES: Int = 3
private const val RECONNECT_CHANGES: Int = 2

class ImapWatchTest : FunSpec({
    val dovecot = dovecot()

    val polled = dovecot(DovecotMode.Minimal)

    context("watching through idle").config(enabledIf = { isDockerAvailable }) {
        test("reports arrivals, changed flags and expunges as they happen") {
            val changes = imap(dovecot.implicit(), configure = { watch { renewAfter = 2.seconds } }) { client ->
                val mailbox = client.freshMailbox()
                coroutineScope {
                    val watch = mailbox.watch()
                    val watched = async { withTimeout(PATIENCE) { watch.take(IDLE_CHANGES).toList() } }
                    delay(SETTLE)
                    val ref = checkNotNull(checkNotNull(mailbox.append(testImapMessage()).valueOrNull).ref)
                    delay(STEP)
                    val set = ImapMessageSet.of(ref)
                    mailbox.addFlags(set, setOf(ImapFlag.FLAGGED))
                    delay(STEP)
                    mailbox.delete(set)
                    watched.await()
                }
            }

            val (arrived, flagged, expunged) = changes
            arrived.shouldBeInstanceOf<ImapChange.Arrived>().messages.uids shouldHaveSize 1
            flagged.shouldBeInstanceOf<ImapChange.FlagsChanged>().flags shouldBe setOf(ImapFlag.FLAGGED)
            expunged.shouldBeInstanceOf<ImapChange.Expunged>().messages.uids shouldHaveSize 1
        }

        test("keeps idling after it renewed the command") {
            val arrived = imap(dovecot.implicit(), configure = { watch { renewAfter = 1.seconds } }) { client ->
                val mailbox = client.freshMailbox()
                coroutineScope {
                    val watched = async { withTimeout(PATIENCE) { mailbox.watch().first() } }
                    delay(SETTLE * 2)
                    mailbox.append(testImapMessage())
                    watched.await()
                }
            }

            arrived.shouldBeInstanceOf<ImapChange.Arrived>()
        }

        test("reconnects after the server dropped it and reports what it missed") {
            val changes = imap(
                dovecot.implicit(),
                configure = {
                    watch { reconnectDelay = 200.milliseconds }
                    pool { validateAfter = 1.milliseconds }
                },
            ) { client ->
                val mailbox = client.freshMailbox()
                coroutineScope {
                    val watch = mailbox.watch()
                    val watched = async { withTimeout(PATIENCE) { watch.take(RECONNECT_CHANGES).toList() } }
                    delay(SETTLE)
                    dovecot.kick()
                    mailbox.append(testImapMessage())
                    watched.await()
                }
            }

            changes[0].shouldBeInstanceOf<ImapChange.Interrupted>()
            changes[1].shouldBeInstanceOf<ImapChange.Arrived>()
        }
    }

    context("watching without idle").config(enabledIf = { isDockerAvailable }) {
        test("polls the server for arrivals") {
            val arrived = imap(polled.implicit(), configure = { watch { pollInterval = 300.milliseconds } }) { client ->
                val mailbox = client.freshMailbox()
                coroutineScope {
                    val watched = async { withTimeout(PATIENCE) { mailbox.watch().first() } }
                    delay(SETTLE)
                    mailbox.append(testImapMessage())
                    watched.await()
                }
            }

            arrived.shouldBeInstanceOf<ImapChange.Arrived>()
        }
    }

    context("a watch that cannot run").config(enabledIf = { isDockerAvailable }) {
        test("stops when the mailbox does not exist") {
            val change = imap(dovecot.implicit()) { client ->
                val watch = client.mailbox(uniqueName("missing")).watch()
                withTimeout(PATIENCE) { watch.first() }
            }

            val stopped = change.shouldBeInstanceOf<ImapChange.Stopped>()
            stopped.failure.shouldBeInstanceOf<ImapFailure.MailboxNotFound>()
        }

        test("stops when too many mailboxes are watched") {
            val change = imap(dovecot.implicit(), configure = { watch { maxWatches = 1 } }) { client ->
                val mailbox = client.freshMailbox()
                coroutineScope {
                    val first = async { mailbox.watch().toList() }
                    delay(SETTLE)
                    val second = withTimeout(PATIENCE) { mailbox.watch().first() }
                    first.cancel()
                    second
                }
            }

            change shouldBe ImapChange.Stopped(ImapFailure.TooManyWatches(1))
        }

        test("ends when the client is closed") {
            val changes = imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                coroutineScope {
                    val watched = async { withTimeout(PATIENCE) { mailbox.watch().toList() } }
                    delay(SETTLE)
                    client.close()
                    watched.await()
                }
            }

            changes.shouldBeEmpty()
        }
    }
})
