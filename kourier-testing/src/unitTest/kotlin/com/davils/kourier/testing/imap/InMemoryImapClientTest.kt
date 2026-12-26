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

package com.davils.kourier.testing.imap

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.HealthStatus
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.size.DataSize
import com.davils.kore.testing.TestClock
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.core.lifecycle.MailClientState
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.search.ImapSearchBuilder
import com.davils.kourier.imap.watch.ImapChange
import com.davils.kourier.testing.imap.fixture.copied
import com.davils.kourier.testing.imap.fixture.found
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.yield
import kotlinx.datetime.LocalDate
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val YEAR: Int = 2026
private const val MONTH: Int = 11
private const val BEFORE: Int = 9
private const val ON: Int = 10
private const val MISSING_UID: Long = 99L
private const val STALE: Long = 999L
private const val INCIDENT: String = "Störung"
private const val RACK: String = "X-Rack"
private const val CHANGES: Int = 3
private const val PARTS: Int = 3
private const val MOVED: Long = 3L

private val archive: ImapMailboxName = ImapMailboxName("Archive")
private val old: ImapMailboxName = ImapMailboxName("Old")
private val unknown: ImapMailboxName = ImapMailboxName("x")
private val received: Instant = Instant.parse("2026-11-10T08:30:00Z")
private val pdf: ByteString = ByteString("%PDF".encodeToByteArray())

private fun incident(): ByteString = testImapMessage {
    subject = INCIDENT
    from = "Monitoring <monitoring@example.com>"
    cc = listOf("lead@example.com")
    html = "<p>down</p>"
    header(name = RACK, value = "R12")
    attach("report.pdf", pdf, ContentType.PDF)
}

private suspend fun InMemoryImapClient.filled(): ImapMessageSet {
    val inbox = mailbox(ImapMailboxName.INBOX)
    inbox.append(incident(), setOf(ImapFlag.FLAGGED), received)
    inbox.append(testImapMessage { subject = "Wartung" }, setOf(ImapFlag.SEEN))
    return checkNotNull(inbox.search { }.valueOrNull)
}

class InMemoryImapClientTest : FunSpec({
    context("mailboxes") {
        test("are created, listed, renamed and deleted") {
            val client = InMemoryImapClient()

            client.create(archive).shouldBeInstanceOf<ImapResult.Success<Unit>>()
            val listed = client.mailboxes().valueOrNull
            listed.orEmpty().map { info -> info.name } shouldContainExactly listOf(archive, ImapMailboxName.INBOX)
            client.rename(from = archive, to = old).shouldBeInstanceOf<ImapResult.Success<Unit>>()
            client.delete(old).shouldBeInstanceOf<ImapResult.Success<Unit>>()
            val remaining = client.mailboxes().valueOrNull
            remaining.orEmpty().single().delimiter shouldBe '/'
        }

        test("report what exists or is missing") {
            val client = InMemoryImapClient(setOf(ImapMailboxName.INBOX, archive))

            client.create(archive) shouldBe ImapResult.Rejected(ImapFailure.MailboxExists(archive), 1)
            client.delete(unknown) shouldBe ImapResult.Rejected(ImapFailure.MailboxNotFound(unknown), 1)
            client.rename(from = unknown, to = archive).shouldBeInstanceOf<ImapResult.Rejected>()
            client.rename(from = ImapMailboxName.INBOX, to = archive) shouldBe
                ImapResult.Rejected(ImapFailure.MailboxExists(archive), 1)
            val missing = client.mailbox(unknown)
            missing.status().shouldBeInstanceOf<ImapResult.Rejected>()
        }
    }

    context("messages") {
        test("are appended, described and read back") {
            val client = InMemoryImapClient(clock = TestClock(received))
            val all = client.filled()
            val inbox = client.mailbox(ImapMailboxName.INBOX)
            val first = all.refs.first()

            val status = inbox.status().valueOrNull.shouldNotBeNull()
            status.messages shouldBe 2L
            status.unseen shouldBe 1L
            val summaries = inbox.summaries(all).valueOrNull.orEmpty()
            summaries.first().envelope.subject shouldBe INCIDENT
            summaries.first().envelope.replyTo shouldBe summaries.first().envelope.from
            val structure = summaries.first().structure
            structure.shouldBeInstanceOf<ImapBodyStructure.Multipart>().parts shouldHaveSize PARTS
            summaries.last().structure.shouldBeInstanceOf<ImapBodyStructure.Part>()
            summaries.last().internalDate shouldBe received
            inbox.message(first).valueOrNull?.html shouldBe "<p>down</p>"
            val raw = checkNotNull(inbox.raw(first).valueOrNull)
            raw.content.toByteArray().decodeToString() shouldContain RACK
            inbox.part(first, "3").valueOrNull?.content shouldBe pdf
            inbox.part(first, "3").valueOrNull?.filename shouldBe "report.pdf"
            inbox.part(first, "9").valueOrNull.shouldBeNull()
            val missing = ImapMessageRef(all.uidValidity, ImapUid(MISSING_UID))
            inbox.message(missing).valueOrNull.shouldBeNull()
            inbox.raw(missing).valueOrNull.shouldBeNull()
            inbox.toString() shouldBe "ImapMailbox(INBOX)"
        }

        test("are found by every criterion") {
            val client = InMemoryImapClient()
            client.filled()
            val inbox = client.mailbox(ImapMailboxName.INBOX)

            suspend fun count(block: ImapSearchBuilder.() -> Unit): Int = inbox.search(block).found()

            count { flagged() } shouldBe 1
            count { unseen() } shouldBe 1
            count { from("monitoring") } shouldBe 1
            count { from("Monitoring") } shouldBe 1
            count { to("ops") } shouldBe 2
            count { cc("lead") } shouldBe 1
            count { bcc("anyone") } shouldBe 0
            count { subject("störung") } shouldBe 1
            count { body("down") } shouldBe 1
            count { text(RACK) } shouldBe 1
            count { header(name = RACK, text = "r12") } shouldBe 1
            count { since(LocalDate(year = YEAR, month = MONTH, day = ON)) } shouldBe 2
            count { on(LocalDate(year = YEAR, month = MONTH, day = ON)) } shouldBe 1
            count { before(LocalDate(year = YEAR, month = MONTH, day = ON)) } shouldBe 0
            count { sentSince(LocalDate(year = YEAR, month = MONTH, day = BEFORE)) } shouldBe 2
            count { larger(DataSize(1L)) } shouldBe 2
            count { smaller(DataSize(1L)) } shouldBe 0
            count { uids(listOf(ImapUid(1L))) } shouldBe 1
            count { not { seen() } } shouldBe 1
            count { or(left = { subject("Wartung") }, right = { subject("none") }) } shouldBe 1
        }

        test("find nothing sent on a date when a message has none") {
            val client = InMemoryImapClient()
            val inbox = client.mailbox(ImapMailboxName.INBOX)
            inbox.append(ByteString("Subject: undated\r\n\r\nbody".encodeToByteArray()))

            inbox.search { sentSince(LocalDate(year = YEAR, month = MONTH, day = ON)) }.found() shouldBe 0
        }

        test("are flagged, copied, moved, deleted and expunged") {
            val client = InMemoryImapClient(setOf(ImapMailboxName.INBOX, archive))
            val all = client.filled()
            val inbox = client.mailbox(ImapMailboxName.INBOX)

            inbox.addFlags(all, setOf(ImapFlag.SEEN))
            inbox.status().valueOrNull?.unseen shouldBe 0L
            inbox.removeFlags(all, setOf(ImapFlag.SEEN))
            inbox.status().valueOrNull?.unseen shouldBe 2L
            inbox.copy(all, archive).copied() shouldBe listOf(ImapUid(1L), ImapUid(2L))
            val head = ImapMessageSet(all.uidValidity, all.uids.take(1))
            inbox.move(head, archive).copied() shouldBe listOf(ImapUid(MOVED))
            val nothing = ImapMessageSet(all.uidValidity, emptyList())
            inbox.delete(nothing).shouldBeInstanceOf<ImapResult.Success<Unit>>()
            inbox.addFlags(ImapMessageSet(all.uidValidity, all.uids.drop(1)), setOf(ImapFlag.DELETED))
            inbox.expunge().shouldBeInstanceOf<ImapResult.Success<Unit>>()
            inbox.status().valueOrNull?.messages shouldBe 0L
            val archived = client.mailbox(archive)
            val inArchive = checkNotNull(archived.search { }.valueOrNull)
            archived.delete(inArchive)
            archived.status().valueOrNull?.messages shouldBe 0L
            inbox.move(all, unknown) shouldBe ImapResult.Rejected(ImapFailure.MailboxNotFound(unknown), 1)
        }

        test("are refused when the uid validity changed") {
            val client = InMemoryImapClient()
            client.filled()
            val stale = ImapMessageSet(ImapUidValidity(STALE), listOf(ImapUid(1L)))

            val result = client.mailbox(ImapMailboxName.INBOX).summaries(stale)

            result
                .shouldBeInstanceOf<ImapResult.Rejected>()
                .failure
                .shouldBeInstanceOf<ImapFailure.UidValidityChanged>()
        }
    }

    context("watching") {
        test("reports arrivals, changed flags and expunges") {
            val client = InMemoryImapClient()
            val inbox = client.mailbox(ImapMailboxName.INBOX)

            val changes = coroutineScope {
                val watch = inbox.watch()
                val watched = async { watch.take(CHANGES).toList() }
                yield()
                val ref = checkNotNull(checkNotNull(inbox.append(testImapMessage()).valueOrNull).ref)
                val set = ImapMessageSet.of(ref)
                inbox.addFlags(set, setOf(ImapFlag.SEEN))
                inbox.delete(set)
                watched.await()
            }

            changes[0].shouldBeInstanceOf<ImapChange.Arrived>()
            changes[1].shouldBeInstanceOf<ImapChange.FlagsChanged>().flags shouldBe setOf(ImapFlag.SEEN)
            changes[2].shouldBeInstanceOf<ImapChange.Expunged>()
        }
    }

    context("the lifetime") {
        test("connects while it is open") {
            val client = InMemoryImapClient()

            client.connect() shouldBe Outcome.Success(Unit)
            client.drain(1.seconds)
            client.connect() shouldBe
                Outcome.Failure(ImapFailure.ConnectionFailed("the client is draining or closed"))
        }

        test("drains, closes and reports its health") {
            val client = InMemoryImapClient()

            client.check() shouldBe Health.Up
            client.drain(1.seconds) shouldBe true
            client.state.value shouldBe MailClientState.Draining
            client.check().status shouldBe HealthStatus.Degraded
            client.mailboxes() shouldBe ImapResult.Closed
            client.close()
            client.check().status shouldBe HealthStatus.Down
        }
    }
})
