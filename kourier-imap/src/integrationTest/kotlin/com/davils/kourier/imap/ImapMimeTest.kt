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

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.fixture.Messages
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.freshMailbox
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapMessageSet
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

private const val INCIDENT: String = "incident.eml"
private const val MESSAGE_ID: String = "incident-4711@example.com"
private const val REPORT: String = "Bericht März.pdf"
private const val SUBJECT: String = "Störung an Rack R12 – Port Gi0/1"
private val sent: Instant = Instant.parse("2026-11-10T08:30:00Z")
private val pdf: ByteString = ByteString("%PDF-1.7 kourier".encodeToByteArray())

class ImapMimeTest : FunSpec({
    val dovecot = dovecot()

    context("a nested message").config(enabledIf = { isDockerAvailable }) {
        test("is parsed into its text, html, attachments and inlines") {
            val mail = imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                val ref = checkNotNull(checkNotNull(mailbox.append(Messages.of(INCIDENT)).valueOrNull).ref)
                mailbox.message(ref).valueOrNull
            }.shouldNotBeNull()

            mail.subject shouldBe SUBJECT
            mail.from shouldContainExactly listOf(
                MailAddress(address = "monitoring@example.com", name = "Kourier Monitoring"),
            )
            mail.to shouldContainExactly listOf(
                MailAddress(address = "ops@example.com", name = "Ops Team"),
                MailAddress("lead@example.com"),
            )
            mail.cc shouldContainExactly listOf(MailAddress(address = "joerg@example.com", name = "Jörg Müller"))
            mail.replyTo shouldContainExactly listOf(MailAddress("noc@example.com"))
            mail.date shouldBe sent
            mail.messageId shouldBe MESSAGE_ID
            mail.inReplyTo shouldBe "alert-42@example.com"
            mail.text shouldBe "Port Gi0/1 ist seit 08:30 gestört. Bitte prüfen, ob die Leitung wieder steht."
            mail.html shouldBe "<p>Port <b>Gi0/1</b> ist gestört.</p><img src=\"cid:logo@kourier\">"
            mail.inlines.single().contentId shouldBe "logo@kourier"
            mail.inlines.single().type shouldBe ContentType.PNG
            mail.attachments.map { attachment -> attachment.filename } shouldContainExactly
                listOf(REPORT, "alert.eml")
            mail.attachments.first().content shouldBe pdf
            mail.attachments.last().type shouldBe ContentType("message/rfc822")
        }

        test("is described by its envelope and body structure") {
            val summary = imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                val ref = checkNotNull(checkNotNull(mailbox.append(Messages.of(INCIDENT)).valueOrNull).ref)
                val summaries = mailbox.summaries(ImapMessageSet.of(ref)).valueOrNull
                summaries.orEmpty().single()
            }

            summary.envelope.subject shouldBe SUBJECT
            summary.envelope.date shouldBe sent
            val cc = summary.envelope.cc
            cc.single().name shouldBe "Jörg Müller"
            summary.envelope.messageId shouldBe MESSAGE_ID
            val structure = summary.structure.shouldBeInstanceOf<ImapBodyStructure.Multipart>()
            structure.parts.map { part -> part.section } shouldContainExactly
                listOf("1.1", "1.2.1", "1.2.2", "2", "3", "3.1")
            val parts = structure.parts.associateBy { part -> part.section }
            val html = parts.getValue("1.2.1")
            val logo = parts.getValue("1.2.2")
            val report = parts.getValue("2")
            val alert = parts.getValue("3")
            html.type shouldBe ContentType.TEXT_HTML
            logo.id shouldBe "logo@kourier"
            report.filename shouldBe REPORT
            report.isAttachment shouldBe true
            alert.nested.shouldNotBeNull()
        }

        test("hands out a single decoded part") {
            val part = imap(dovecot.implicit()) { client ->
                val mailbox = client.freshMailbox()
                val ref = checkNotNull(checkNotNull(mailbox.append(Messages.of(INCIDENT)).valueOrNull).ref)
                mailbox.part(ref, "2").valueOrNull
            }.shouldNotBeNull()

            part.content shouldBe pdf
            part.filename shouldBe REPORT
            part.type shouldBe ContentType.PDF
        }
    }
})
