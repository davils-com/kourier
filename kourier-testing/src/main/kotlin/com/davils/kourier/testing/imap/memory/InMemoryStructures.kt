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

package com.davils.kourier.testing.imap.memory

import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.message.ImapBodyStructure
import com.davils.kourier.imap.message.ImapDisposition
import com.davils.kourier.imap.message.ImapEnvelope
import com.davils.kourier.imap.message.ImapPart
import com.davils.kourier.imap.mime.ImapMail
import kotlinx.io.bytestring.ByteString

internal object InMemoryStructures {
    private const val ATTACHMENT: String = "attachment"
    private const val FILENAME: String = "filename"
    private const val ENCODING: String = "8bit"
    private const val MIXED: String = "multipart/mixed"

    fun envelopeOf(mail: ImapMail): ImapEnvelope = ImapEnvelope(
        date = mail.date,
        subject = mail.subject,
        from = mail.from,
        sender = mail.from,
        replyTo = mail.replyTo.ifEmpty { mail.from },
        to = mail.to,
        cc = mail.cc,
        bcc = emptyList(),
        inReplyTo = mail.inReplyTo,
        messageId = mail.messageId,
    )

    fun partsOf(mail: ImapMail): List<ImapPart> {
        val texts = listOfNotNull(
            mail.text?.let { text -> textPart(ContentType.TEXT_PLAIN, text) },
            mail.html?.let { html -> textPart(ContentType.TEXT_HTML, html) },
        )
        val files = mail.attachments.map { attachment ->
            ImapPart(
                section = "",
                type = attachment.type,
                filename = attachment.filename,
                content = attachment.content,
            )
        }
        val inlines = mail.inlines.map { inline ->
            ImapPart(
                section = "",
                type = inline.type,
                filename = null,
                content = inline.content,
            )
        }
        val parts = buildList {
            addAll(texts)
            addAll(files)
            addAll(inlines)
        }
        return parts.mapIndexed { index, part ->
            ImapPart(section = "${index + 1}", type = part.type, filename = part.filename, content = part.content)
        }
    }

    fun structureOf(mail: ImapMail): ImapBodyStructure {
        val leaves = partsOf(mail).map(::leafOf)
        return leaves.singleOrNull()
            ?: ImapBodyStructure.Multipart(
                section = "",
                type = ContentType(MIXED),
                parameters = emptyMap(),
                children = leaves,
            )
    }

    private fun textPart(type: ContentType, text: String): ImapPart =
        ImapPart(section = "", type = type, filename = null, content = ByteString(text.encodeToByteArray()))

    private fun leafOf(part: ImapPart): ImapBodyStructure.Part = ImapBodyStructure.Part(
        section = part.section,
        type = part.type,
        parameters = emptyMap(),
        id = null,
        description = null,
        encoding = ENCODING,
        size = part.content.size.toLong(),
        disposition = part.filename?.let { filename -> ImapDisposition(ATTACHMENT, mapOf(FILENAME to filename)) },
        nested = null,
    )
}
