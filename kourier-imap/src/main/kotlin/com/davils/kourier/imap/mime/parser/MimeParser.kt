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

package com.davils.kourier.imap.mime.parser

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.mime.ImapAttachment
import com.davils.kourier.imap.mime.ImapHeader
import com.davils.kourier.imap.mime.ImapHeaders
import com.davils.kourier.imap.mime.ImapInline
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.mime.codec.EncodedWords
import com.davils.kourier.imap.mime.codec.MimeCharsets
import com.davils.kourier.imap.mime.codec.TransferEncodings
import com.davils.kourier.imap.mime.header.AddressList
import com.davils.kourier.imap.mime.header.MailDates
import com.davils.kourier.imap.mime.header.MimeHead
import kotlinx.io.bytestring.ByteString

/**
 * Parses a raw message of RFC 5322 and its MIME structure into an [ImapMail], within [MimeLimits].
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @param limits the limits of the parser.
 * @since 1.0.0
 */
@DavilsInternal
public class MimeParser(private val limits: MimeLimits) {
    /**
     * Parses a raw message within the limits; a message beyond them fails with [MimeLimitException].
     *
     * @param bytes the raw message.
     * @return the parsed mail.
     * @since 1.0.0
     */
    public fun parse(bytes: ByteArray): ImapMail {
        val counter = PartCounter(limits.maxParts)
        val root = entity(bytes, depth = 0, counter = counter)
        val collected = Collected()
        collect(root, collected)
        val head = root.head
        return ImapMail(
            headers = ImapHeaders(
                head.raw.map { header -> ImapHeader(name = header.name, value = decoded(header.value)) },
            ),
            subject = head.value(SUBJECT)?.let(::decoded),
            from = AddressList.parse(head.value(FROM)),
            to = AddressList.parse(head.value(TO)),
            cc = AddressList.parse(head.value(CC)),
            replyTo = AddressList.parse(head.value(REPLY_TO)),
            date = MailDates.parse(head.value(DATE)),
            messageId = head.value(MESSAGE_ID)?.let(::identifier),
            inReplyTo = head.value(IN_REPLY_TO)?.let(::identifier),
            text = collected.text,
            html = collected.html,
            attachments = collected.attachments.toList(),
            inlines = collected.inlines.toList(),
        )
    }

    private fun entity(bytes: ByteArray, depth: Int, counter: PartCounter): MimeEntity {
        if (depth > limits.maxDepth) throw MimeLimitException("The message nests parts deeper than ${limits.maxDepth}")
        counter.count()
        val head = MimeHead.parse(bytes)
        val body = bytes.copyOfRange(fromIndex = head.bodyStart, toIndex = bytes.size)
        val shell = MimeEntity(head, body, emptyList())
        val boundary = shell.type.parameter(BOUNDARY)?.takeIf { shell.isMultipart } ?: return shell
        val children = Boundaries.split(body, boundary).map { part -> entity(part, depth + 1, counter) }
        return MimeEntity(head, body, children)
    }

    private fun collect(entity: MimeEntity, collected: Collected) {
        if (entity.isMultipart) return entity.children.forEach { child -> collect(child, collected) }
        val content = TransferEncodings.decode(entity.encoding, entity.body)
        val filename = filenameOf(entity)
        val isAttachment = entity.disposition?.value == ATTACHMENT || filename != null
        val type = entity.type.value
        val isText = !isAttachment && type == TEXT_PLAIN && collected.text == null
        val isHtml = !isAttachment && type == TEXT_HTML && collected.html == null
        if (isText) collected.text = MimeCharsets.decode(content, entity.type.parameter(CHARSET))
        if (isHtml) collected.html = MimeCharsets.decode(content, entity.type.parameter(CHARSET))
        if (isText || isHtml) return
        attach(entity = entity, content = content, filename = filename, collected = collected)
    }

    private fun attach(entity: MimeEntity, content: ByteArray, filename: String?, collected: Collected) {
        val type = ContentType(entity.type.value)
        val contentId = entity.contentId
        val isInline = contentId != null && entity.disposition?.value != ATTACHMENT && filename == null
        if (isInline) {
            collected.inlines += ImapInline(contentId, type, ByteString(content))
            return
        }
        collected.attachments += ImapAttachment(
            filename = filename,
            type = type,
            content = ByteString(content),
            contentId = contentId,
        )
    }

    private fun filenameOf(entity: MimeEntity): String? =
        entity.disposition?.parameter(FILENAME) ?: entity.type.parameter(NAME)

    private fun decoded(value: String): String = EncodedWords.decode(value)

    private fun identifier(value: String): String = value.trim().removeSurrounding(prefix = "<", suffix = ">")

    private class PartCounter(private val limit: Int) {
        private var parts = 0

        fun count() {
            parts += 1
            if (parts > limit) throw MimeLimitException("The message has more than $limit parts")
        }
    }

    private class Collected {
        var text: String? = null

        var html: String? = null

        val attachments: MutableList<ImapAttachment> = mutableListOf()

        val inlines: MutableList<ImapInline> = mutableListOf()
    }

    private companion object {
        private const val SUBJECT: String = "Subject"
        private const val FROM: String = "From"
        private const val TO: String = "To"
        private const val CC: String = "Cc"
        private const val REPLY_TO: String = "Reply-To"
        private const val DATE: String = "Date"
        private const val MESSAGE_ID: String = "Message-ID"
        private const val IN_REPLY_TO: String = "In-Reply-To"
        private const val BOUNDARY: String = "boundary"
        private const val CHARSET: String = "charset"
        private const val FILENAME: String = "filename"
        private const val NAME: String = "name"
        private const val ATTACHMENT: String = "attachment"
        private const val TEXT_PLAIN: String = "text/plain"
        private const val TEXT_HTML: String = "text/html"
    }
}
