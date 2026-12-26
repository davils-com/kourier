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

@file:OptIn(DavilsInternal::class)

package com.davils.kourier.imap

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.size.DataSize
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.fixture.rejection
import com.davils.kourier.imap.mailbox.ImapMailboxInfo
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.mailbox.ImapMailboxStatus
import com.davils.kourier.imap.mailbox.ImapSpecialUse
import com.davils.kourier.imap.message.ImapAppended
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapCopied
import com.davils.kourier.imap.message.ImapDisposition
import com.davils.kourier.imap.message.ImapEnvelope
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapPart
import com.davils.kourier.imap.message.ImapRawMessage
import com.davils.kourier.imap.message.ImapSummary
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.mime.ImapAttachment
import com.davils.kourier.imap.mime.ImapHeader
import com.davils.kourier.imap.mime.ImapHeaders
import com.davils.kourier.imap.mime.ImapInline
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapFailureKind
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.protocol.ImapResponse
import com.davils.kourier.imap.protocol.ImapResponseCode
import com.davils.kourier.imap.protocol.ImapStatus
import com.davils.kourier.imap.search.ImapAddressField
import com.davils.kourier.imap.search.ImapDateRelation
import com.davils.kourier.imap.search.ImapSearch
import com.davils.kourier.imap.watch.ImapChange
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.datetime.LocalDate
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

private const val SERVER: String = "imap.example.com:993"
private const val REASON: String = "reason"
private const val TEXT: String = "text"

private val inbox: ImapMailboxName = ImapMailboxName.INBOX
private val refused = rejection()
private val validity: ImapUidValidity = ImapUidValidity(7L)
private val ref: ImapMessageRef = ImapMessageRef(uidValidity = validity, uid = ImapUid(1L))
private val set: ImapMessageSet = ImapMessageSet(uidValidity = validity, uids = listOf(ImapUid(1L)))
private val instant: Instant = Instant.fromEpochSeconds(0L)
private val address: MailAddress = MailAddress(address = "jane@example.com")
private val response: ImapResponse = ImapResponse(
    status = ImapStatus.No,
    code = ImapResponseCode(name = ImapResponseCode.LIMIT, text = null),
    text = REASON,
)

private fun part(): ImapBodyStructure.Part = ImapBodyStructure.Part(
    section = "1",
    type = ContentType.TEXT_PLAIN,
    parameters = mapOf("charset" to "utf-8"),
    id = null,
    description = TEXT,
    encoding = "7BIT",
    size = 4L,
    disposition = ImapDisposition(type = "inline", parameters = emptyMap()),
    nested = null,
)

private fun envelope(): ImapEnvelope = ImapEnvelope(
    date = instant,
    subject = null,
    from = listOf(address),
    sender = emptyList(),
    replyTo = emptyList(),
    to = listOf(address),
    cc = emptyList(),
    bcc = emptyList(),
    inReplyTo = null,
    messageId = TEXT,
)

private val values: List<() -> Any> = listOf(
    { ImapEvent.SessionOpened(SERVER) },
    { ImapEvent.SessionFailed(SERVER, ImapFailureKind.TimedOut) },
    { ImapEvent.SessionClosed(SERVER) },
    { ImapEvent.Rejected(server = SERVER, operation = ImapOperation.Copy, failure = ImapFailureKind.MailboxExists) },
    {
        ImapEvent.Failed(
            server = SERVER,
            operation = ImapOperation.Move,
            failure = ImapFailureKind.TimedOut,
            attempts = 2,
        )
    },
    { ImapEvent.Refused(server = SERVER, operation = ImapOperation.Raw) },
    { ImapEvent.WatchStarted(server = SERVER, mailbox = inbox) },
    { ImapEvent.WatchInterrupted(server = SERVER, mailbox = inbox, failure = ImapFailureKind.ConnectionLost) },
    { ImapEvent.WatchStopped(server = SERVER, mailbox = inbox) },
    {
        ImapMailboxInfo(
            name = inbox,
            delimiter = '/',
            specialUse = ImapSpecialUse.Sent,
            isSelectable = true,
            hasChildren = null,
        )
    },
    {
        ImapMailboxStatus(
            name = inbox,
            messages = 1L,
            unseen = 0L,
            uidNext = ImapUid(2L),
            uidValidity = validity,
        )
    },
    { part() },
    {
        ImapBodyStructure.Multipart(
            section = "",
            type = ContentType("multipart/mixed"),
            parameters = emptyMap(),
            children = listOf(part()),
        )
    },
    { ref },
    { set },
    { response },
    { ImapAttachment(filename = "a.pdf", type = ContentType.PDF, content = ByteString(1), contentId = null) },
    { ImapAppended(ref) },
    { ImapAppended(null) },
    { ImapInline(contentId = "logo", type = ContentType.PNG, content = ByteString(1)) },
    { ImapPart(section = "2", type = ContentType.PDF, filename = null, content = ByteString(1)) },
    { ImapCopied(set) },
    { ImapRawMessage(ref = ref, content = ByteString(1)) },
    {
        ImapSummary(
            ref = ref,
            flags = setOf(ImapFlag.SEEN),
            size = 4L,
            internalDate = instant,
            envelope = envelope(),
            structure = part(),
        )
    },
    { envelope() },
    { ImapDisposition(type = "attachment", parameters = mapOf("filename" to "a.pdf")) },
    { ImapHeaders(listOf(ImapHeader(name = "Subject", value = TEXT))) },
    { ImapHeader(name = "Subject", value = TEXT) },
    {
        ImapMail(
            headers = ImapHeaders(emptyList()),
            subject = TEXT,
            from = listOf(address),
            to = emptyList(),
            cc = emptyList(),
            replyTo = emptyList(),
            date = null,
            messageId = null,
            inReplyTo = null,
            text = TEXT,
            html = null,
            attachments = emptyList(),
            inlines = emptyList(),
        )
    },
    { ImapFailure.ConnectionFailed(REASON) },
    { ImapFailure.ConnectionLost(REASON) },
    { ImapFailure.TimedOut(REASON) },
    { ImapFailure.ServiceUnavailable(response) },
    { ImapFailure.TlsFailed(TlsFailure.Expired) },
    { ImapFailure.AuthenticationUnavailable(REASON) },
    { ImapFailure.AuthenticationUnavailable(REASON, isTransient = true) },
    { ImapFailure.AuthenticationFailed(response) },
    { ImapFailure.CommandRejected(response) },
    { ImapFailure.MailboxNotFound(inbox) },
    { ImapFailure.MailboxExists(inbox) },
    { ImapFailure.UidValidityChanged(expected = validity, actual = ImapUidValidity(8L)) },
    { ImapFailure.ExtensionUnavailable("MOVE") },
    { ImapFailure.TooManyWatches(1) },
    { ImapFailure.MessageTooLarge(size = 2L, limit = 1L) },
    { ImapFailure.ProtocolViolation(REASON) },
    { ImapFailure.Ambiguous(REASON) },
    { ImapResult.Success(value = TEXT, attempts = 1) },
    { ImapResult.Rejected(failure = ImapFailure.TlsUnavailable, attempts = 1) },
    { ImapResult.Failed(failure = ImapFailure.TimedOut(REASON), attempts = 2) },
    { ImapResult.Refused(refused) },
    { ImapSearch.Flag(flag = ImapFlag.SEEN, isSet = true) },
    { ImapSearch.Address(field = ImapAddressField.From, text = TEXT) },
    { ImapSearch.Subject(TEXT) },
    { ImapSearch.Body(TEXT) },
    { ImapSearch.Text(TEXT) },
    { ImapSearch.Header(name = "X-Ticket", text = TEXT) },
    { ImapSearch.Received(relation = ImapDateRelation.Since, date = LocalDate(year = 2026, month = 1, day = 1)) },
    { ImapSearch.Sent(relation = ImapDateRelation.Before, date = LocalDate(year = 2026, month = 1, day = 1)) },
    { ImapSearch.Larger(DataSize(1L)) },
    { ImapSearch.Smaller(DataSize(1L)) },
    { ImapSearch.Uids(listOf(ImapUid(1L))) },
    { ImapSearch.Not(ImapSearch.All) },
    { ImapSearch.Or(left = ImapSearch.All, right = ImapSearch.Subject(TEXT)) },
    { ImapSearch.And(listOf(ImapSearch.All)) },
    { ImapChange.Arrived(set) },
    { ImapChange.Expunged(set) },
    { ImapChange.FlagsChanged(ref = ref, flags = setOf(ImapFlag.FLAGGED)) },
    { ImapChange.Invalidated(validity) },
    { ImapChange.Interrupted(ImapFailure.ConnectionLost(REASON)) },
    { ImapChange.Stopped(ImapFailure.TooManyWatches(1)) },
    { ActionOutcome.Done(TEXT) },
    { ActionOutcome.Failed(ImapFailure.TlsUnavailable) },
)

class ValueSemanticsTest : FunSpec({
    context("every value") {
        test("equals an equal value, hashes alike, renders alike and differs from other types") {
            values.forEach { sample ->
                val value = sample()
                val copy = sample()

                value shouldBe copy
                value.hashCode() shouldBe copy.hashCode()
                value.toString() shouldBe copy.toString()
                value.equals(REASON) shouldBe false
                value shouldNotBe Any()
            }
        }
    }

    context("values that differ") {
        test("are not equal") {
            ImapFailure.TlsFailed(TlsFailure.Expired) shouldNotBe ImapFailure.TlsFailed(TlsFailure.Revoked)
            ImapFailure.TooManyWatches(1) shouldNotBe ImapFailure.TooManyWatches(2)
            ImapCopied(set) shouldNotBe ImapCopied(null)
            ImapCopied(null).toString() shouldBe "ImapCopied(target=none)"
            ActionOutcome.Done(TEXT) shouldNotBe ActionOutcome.Done(REASON)
            ImapResponseCode(
                name = ImapResponseCode.LIMIT,
                text = TEXT,
            ) shouldNotBe ImapResponseCode(name = ImapResponseCode.LIMIT, text = null)
        }
    }

    context("objects") {
        test("render their names") {
            ImapResult.Closed.toString() shouldBe "Closed"
            ImapFailure.TlsUnavailable.toString() shouldBe "TlsUnavailable"
            ImapSearch.All.toString() shouldBe "All"
        }
    }

    context("missing credentials") {
        test("differ by whether they may pass") {
            val lasting = ImapFailure.AuthenticationUnavailable(REASON)

            lasting.isTransient shouldBe false
            lasting shouldNotBe ImapFailure.AuthenticationUnavailable(REASON, isTransient = true)
        }
    }
})
