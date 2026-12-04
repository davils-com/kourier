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

import com.davils.kore.core.size.kibibytes
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.fixture.copied
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.found
import com.davils.kourier.imap.fixture.freshMailbox
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.testing.imap.testImapMessage
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.datetime.LocalDate
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

private val received: Instant = Instant.parse("2026-11-01T10:15:30Z")
private const val REPORT_LINES: Int = 200
private val report: ByteString = ByteString("%PDF-1.7 kourier report\n".repeat(REPORT_LINES).encodeToByteArray())
private const val CUTOFF_YEAR: Int = 2026
private const val CUTOFF_MONTH: Int = 10
private const val CUTOFF_DAY: Int = 31
private const val TARGET_MESSAGES: Long = 3L
private const val RACK: String = "X-Rack"
private const val MAINTENANCE: String = "Wartung"
private val cutoff: LocalDate = LocalDate(year = CUTOFF_YEAR, month = CUTOFF_MONTH, day = CUTOFF_DAY)
private const val SUBJECT: String = "Rack R12 – Störung an Port Gi0/1"

private fun incident(): ByteString = testImapMessage {
    from = "monitoring@example.com"
    to = listOf("ops@example.com")
    cc = listOf("lead@example.com")
    subject = SUBJECT
    text = "Port Gi0/1 ist seit 08:30 down."
    html = "<p>Port <b>Gi0/1</b> ist down.</p>"
    header(name = RACK, value = "R12")
    attach("Bericht März.pdf", report, ContentType.PDF)
}

class ImapMessagesTest : FunSpec({
    val dovecot = dovecot()

    context("appending and reading").config(enabledIf = { isDockerAvailable }) {
        test("stores a message and reads it back in every form") {
            imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                val appended = mailbox.append(incident(), setOf(ImapFlag.FLAGGED), received)
                val ref = appended.valueOrNull?.ref.shouldNotBeNull()

                val summaries = mailbox.summaries(ImapMessageSet.of(ref)).valueOrNull
                val summary = summaries.orEmpty().single()
                summary.flags shouldBe setOf(ImapFlag.FLAGGED)
                summary.internalDate shouldBe received
                summary.envelope.subject shouldBe SUBJECT
                val envelope = summary.envelope
                envelope.from.single().address shouldBe "monitoring@example.com"
                envelope.cc.single().address shouldBe "lead@example.com"
                val structure = summary.structure.shouldBeInstanceOf<ImapBodyStructure.Multipart>()
                structure.parts.map { part -> part.section } shouldContainExactly listOf("1", "2", "3")
                structure.parts.last().filename shouldBe "Bericht März.pdf"

                val mail = mailbox.message(ref).valueOrNull.shouldNotBeNull()
                mail.subject shouldBe SUBJECT
                mail.text shouldBe "Port Gi0/1 ist seit 08:30 down."
                mail.html shouldBe "<p>Port <b>Gi0/1</b> ist down.</p>"
                mail.headers[RACK] shouldBe "R12"
                mail.attachments.single().content shouldBe report

                val raw = mailbox.raw(ref).valueOrNull.shouldNotBeNull()
                raw.content.toByteArray().decodeToString() shouldContain "X-Rack: R12"

                val part = mailbox.part(ref, "3").valueOrNull.shouldNotBeNull()
                part.content shouldBe report
                part.type shouldBe ContentType.PDF
                mailbox.part(ref, "9").valueOrNull shouldBe null
            }
        }

        test("finds messages by their criteria") {
            imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                mailbox.append(incident(), receivedAt = received)
                mailbox.append(testImapMessage { subject = MAINTENANCE }, setOf(ImapFlag.SEEN), received)

                mailbox.search { }.found() shouldBe 2
                mailbox.search { unseen() }.found() shouldBe 1
                mailbox.search { seen() }.found() shouldBe 1
                mailbox.search { subject("Störung") }.found() shouldBe 1
                mailbox.search { from("monitoring") }.found() shouldBe 1
                mailbox.search { cc("lead") }.found() shouldBe 1
                mailbox.search { header(name = RACK, text = "R12") }.found() shouldBe 1
                mailbox.search { since(cutoff) }.found() shouldBe 2
                mailbox.search { before(cutoff) }.found() shouldBe 0
                mailbox.search { larger(1.kibibytes) }.found() shouldBe 1
                mailbox.search { smaller(1.kibibytes) }.found() shouldBe 1
                mailbox.search { not { seen() } }.found() shouldBe 1
                val found = mailbox.search {
                    or(
                        left = { subject(MAINTENANCE) },
                        right = { subject("Störung") },
                    )
                }
                found.found() shouldBe 2
            }
        }
    }

    context("changing messages").config(enabledIf = { isDockerAvailable }) {
        test("flags, copies, moves and deletes messages") {
            imap(dovecot.implicit()) { client ->
                val source = client.freshMailbox("source")
                val target = client.freshMailbox("target")
                source.append(incident())
                source.append(testImapMessage { subject = MAINTENANCE })
                val all = source.search { }.valueOrNull.shouldNotBeNull()

                source.addFlags(all, setOf(ImapFlag.SEEN)).shouldBeInstanceOf<ImapResult.Success<Unit>>()
                source.search { unseen() }.found() shouldBe 0
                source.removeFlags(all, setOf(ImapFlag.SEEN))
                source.search { seen() }.found() shouldBe 0

                source.copy(all, target.name).copied() shouldHaveSize 2
                val moved = source.move(ImapMessageSet(all.uidValidity, all.uids.take(1)), target.name)
                moved.copied() shouldHaveSize 1
                target.status().valueOrNull?.messages shouldBe TARGET_MESSAGES
                source.status().valueOrNull?.messages shouldBe 1L

                source.delete(ImapMessageSet(all.uidValidity, all.uids.drop(1)))
                source.status().valueOrNull?.messages shouldBe 0L

                val inTarget = target.search { }.valueOrNull.shouldNotBeNull()
                target.addFlags(inTarget, setOf(ImapFlag.DELETED))
                target.expunge().shouldBeInstanceOf<ImapResult.Success<Unit>>()
                target.status().valueOrNull?.messages shouldBe 0L
            }
        }

        test("refuses a set whose uid validity changed") {
            imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                val stale = ImapMessageSet(ImapUidValidity(1L), emptyList())

                val result = mailbox.summaries(stale).shouldBeInstanceOf<ImapResult.Rejected>()

                result.failure.shouldBeInstanceOf<ImapFailure.UidValidityChanged>()
            }
        }
    }
})
