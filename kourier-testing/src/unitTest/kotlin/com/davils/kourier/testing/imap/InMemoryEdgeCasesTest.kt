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

import com.davils.kore.core.size.DataSize
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.search.ImapSearchBuilder
import com.davils.kourier.testing.imap.fixture.copied
import com.davils.kourier.testing.imap.fixture.found
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.datetime.LocalDate
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

private const val YEAR: Int = 2027
private val receivedAt: Instant = Instant.parse("2026-11-10T08:30:00Z")
private const val LARGE: Long = 100_000L
private val archive: ImapMailboxName = ImapMailboxName("Archive")

private val htmlOnly: ByteString = ByteString(
    crlf(
        "Reply-To: replies@example.com",
        "Content-Type: multipart/related; boundary=r",
        "",
        "--r",
        "Content-Type: text/html",
        "",
        "<p>x</p>",
        "--r",
        "Content-Type: image/png",
        "Content-ID: <i>",
        "",
        "PNG",
        "--r--",
    ).encodeToByteArray(),
)

class InMemoryEdgeCasesTest : FunSpec({
    context("structures") {
        test("describe html, inline parts and the reply address") {
            val client = InMemoryImapClient()
            val inbox = client.mailbox(ImapMailboxName.INBOX)
            val ref = checkNotNull(checkNotNull(inbox.append(htmlOnly).valueOrNull).ref)

            val summaries = inbox.summaries(ImapMessageSet.of(ref)).valueOrNull
            val summary = summaries.orEmpty().single()

            val replyTo = summary.envelope.replyTo
            replyTo.single().address shouldBe "replies@example.com"
            val parts = summary.structure.shouldBeInstanceOf<ImapBodyStructure.Multipart>().parts
            parts.map { part -> part.section } shouldBe listOf("1", "2")
            inbox.part(ref, "2").valueOrNull?.filename shouldBe null
        }
    }

    context("searching") {
        test("misses what does not match") {
            val client = InMemoryImapClient()
            val inbox = client.mailbox(ImapMailboxName.INBOX)
            inbox.append(testImapMessage(), setOf(ImapFlag.SEEN), receivedAt)

            suspend fun count(block: ImapSearchBuilder.() -> Unit): Int = inbox.search(block).found()

            count { larger(DataSize(LARGE)) } shouldBe 0
            count { smaller(DataSize(LARGE)) } shouldBe 1
            count { or(left = { seen() }, right = { flagged() }) } shouldBe 1
            count { or(left = { flagged() }, right = { seen() }) } shouldBe 1
            count {
                seen()
                flagged()
            } shouldBe 0
            count { subject("nothing") } shouldBe 0
            count { before(LocalDate(year = YEAR, month = 1, day = 1)) } shouldBe 1
            count { sentBefore(LocalDate(year = YEAR, month = 1, day = 1)) } shouldBe 1
        }
    }

    context("messages without a subject") {
        test("never match a subject") {
            val client = InMemoryImapClient()
            val inbox = client.mailbox(ImapMailboxName.INBOX)
            inbox.append(ByteString(crlf("From: a@example.com", "", "body").encodeToByteArray()))

            inbox.search { subject("x") }.found() shouldBe 0
        }
    }

    context("changes") {
        test("leave other messages alone and copy nothing quietly") {
            val client = InMemoryImapClient(setOf(ImapMailboxName.INBOX, archive))
            val inbox = client.mailbox(ImapMailboxName.INBOX)
            inbox.append(testImapMessage())
            inbox.append(testImapMessage())
            val all = checkNotNull(inbox.search { }.valueOrNull)

            inbox.addFlags(ImapMessageSet(all.uidValidity, listOf(ImapUid(1L))), setOf(ImapFlag.FLAGGED))
            val nothing = ImapMessageSet(all.uidValidity, emptyList())
            inbox.copy(nothing, archive).copied() shouldHaveSize 0
            inbox.search { flagged() }.found() shouldBe 1
        }
    }
})

private fun crlf(vararg lines: String): String = lines.joinToString(separator = "\r\n")
