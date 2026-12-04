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

package com.davils.kourier.imap.action.response

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.codec.ImapDates
import com.davils.kourier.imap.fetch.BodyStructures
import com.davils.kourier.imap.fetch.Envelopes
import com.davils.kourier.imap.fetch.FetchAttributes
import com.davils.kourier.imap.fetch.Flags
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapPart
import com.davils.kourier.imap.message.ImapRawMessage
import com.davils.kourier.imap.message.ImapSummary
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.mime.codec.TransferEncodings
import com.davils.kourier.imap.mime.parser.MimeLimitException
import com.davils.kourier.imap.mime.parser.MimeParser
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.bytesOrNull
import com.davils.kourier.imap.protocol.value.number
import com.davils.kourier.imap.protocol.value.textOrNull
import kotlinx.io.bytestring.ByteString

internal class FetchResponses(private val structures: BodyStructures, private val mime: MimeParser) {
    fun searched(result: CommandResult, validity: ImapUidValidity): ImapMessageSet {
        val uids = result.data(SEARCH).flatMap { data -> data.values.map(ImapValue::number) }
        return ImapMessageSet(validity, uids.toSortedSet().map(::ImapUid))
    }

    fun summaries(result: CommandResult, set: ImapMessageSet): List<ImapSummary> {
        val requested = set.uids.toSet()
        val summaries = fetched(result).mapNotNull { attributes -> summaryOf(set.uidValidity, attributes) }
        return summaries.filter { summary -> summary.ref.uid in requested }.sortedBy { summary -> summary.ref.uid }
    }

    fun raw(result: CommandResult, ref: ImapMessageRef): ImapRawMessage? {
        val value = attributesOf(result, ref.uid)?.get(WHOLE_BODY)
        val bytes = value?.bytesOrNull() ?: return null
        return ImapRawMessage(ref, ByteString(bytes))
    }

    fun mail(raw: ImapRawMessage?): ActionOutcome<ImapMail?> = try {
        ActionOutcome.Done(raw?.let { message -> mime.parse(message.content.toByteArray()) })
    } catch (failure: MimeLimitException) {
        ActionOutcome.Failed(ImapFailure.ProtocolViolation(failure.reason))
    }

    fun part(result: CommandResult, uid: ImapUid, section: String): ImapPart? {
        val attributes = attributesOf(result, uid) ?: return null
        return partIn(attributes, section)
    }

    private fun partIn(attributes: FetchAttributes, section: String): ImapPart? {
        val structure = structures.of(attributes.required(BODYSTRUCTURE))
        val part = structure.parts.firstOrNull { candidate -> candidate.section == section }
        val bytes = attributes["$BODY[$section]"]?.bytesOrNull()
        if (part == null || bytes == null) return null
        return ImapPart(
            section = section,
            type = part.type,
            filename = part.filename,
            content = ByteString(TransferEncodings.decode(part.encoding, bytes)),
        )
    }

    private fun summaryOf(validity: ImapUidValidity, attributes: FetchAttributes): ImapSummary? {
        val envelope = attributes[ENVELOPE] ?: return null
        val internal = attributes.required(INTERNALDATE)
        val text = internal.textOrNull().orEmpty()
        val date = ImapDates.parse(text) ?: throw ImapProtocolException("The server sent no readable internal date")
        return ImapSummary(
            ref = ImapMessageRef(validity, uidOf(attributes)),
            flags = Flags.of(attributes[FLAGS]),
            size = attributes.required(SIZE).number(),
            internalDate = date,
            envelope = Envelopes.of(envelope),
            structure = structures.of(attributes.required(BODYSTRUCTURE)),
        )
    }

    private fun attributesOf(result: CommandResult, uid: ImapUid): FetchAttributes? =
        fetched(result).firstOrNull { attributes -> attributes[UID]?.number() == uid.value }

    private fun fetched(result: CommandResult): List<FetchAttributes> =
        result.numbered(FETCH).map { fetch -> FetchAttributes.of(fetch.values) }

    private fun uidOf(attributes: FetchAttributes): ImapUid = ImapUid(attributes.required(UID).number())

    private companion object {
        private const val SEARCH: String = "SEARCH"
        private const val FETCH: String = "FETCH"
        private const val UID: String = "UID"
        private const val FLAGS: String = "FLAGS"
        private const val INTERNALDATE: String = "INTERNALDATE"
        private const val SIZE: String = "RFC822.SIZE"
        private const val ENVELOPE: String = "ENVELOPE"
        private const val BODYSTRUCTURE: String = "BODYSTRUCTURE"
        private const val BODY: String = "BODY"
        private const val WHOLE_BODY: String = "BODY[]"
    }
}
