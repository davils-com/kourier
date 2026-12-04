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

package com.davils.kourier.smtp.mime

import com.davils.kourier.core.content.ContentType
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.message.MailAttachment
import com.davils.kourier.smtp.message.MailInline
import kotlin.io.encoding.Base64

internal class MimeBody(private val boundary: () -> String) {
    fun of(mail: Mail): MimePart {
        val content = contentOf(mail)
        val related = relatedOf(content, mail.inlines)
        if (mail.attachments.isEmpty()) return related
        return MimePart.Multipart(
            subtype = MIXED,
            boundary = boundary(),
            parts = listOf(related) + mail.attachments.map(::attachment),
        )
    }

    private fun contentOf(mail: Mail): MimePart {
        val parts = listOfNotNull(
            mail.text?.let { text -> text(ContentType.TEXT_PLAIN, text) },
            mail.html?.let { html -> text(ContentType.TEXT_HTML, html) },
        )
        if (parts.size == 1) return parts.single()
        return MimePart.Multipart(subtype = ALTERNATIVE, boundary = boundary(), parts = parts)
    }

    private fun relatedOf(content: MimePart, inlines: List<MailInline>): MimePart {
        if (inlines.isEmpty()) return content
        return MimePart.Multipart(
            subtype = RELATED,
            boundary = boundary(),
            parts = listOf(content) + inlines.map(::inline),
        )
    }

    private fun text(type: ContentType, text: String): MimePart = MimePart.Leaf(
        headers = listOf(
            HeaderLines.line(name = CONTENT_TYPE, value = "$type; charset=UTF-8"),
            HeaderLines.line(name = TRANSFER_ENCODING, value = QUOTED_PRINTABLE),
        ),
        body = QuotedPrintable.encode(text),
    )

    private fun attachment(attachment: MailAttachment): MimePart = MimePart.Leaf(
        headers = listOf(
            HeaderLines.line(name = CONTENT_TYPE, value = "${attachment.type}; name=${nameOf(attachment.name)}"),
            HeaderLines.line(name = DISPOSITION, value = "attachment; ${filenameOf(attachment.name)}"),
            HeaderLines.line(name = TRANSFER_ENCODING, value = BASE64),
        ),
        body = Base64.Mime.encode(attachment.content.toByteArray()),
    )

    private fun inline(inline: MailInline): MimePart = MimePart.Leaf(
        headers = listOf(
            HeaderLines.line(name = CONTENT_TYPE, value = inline.type.value),
            HeaderLines.line(name = CONTENT_ID, value = "<${inline.contentId}>"),
            HeaderLines.line(name = DISPOSITION, value = INLINE),
            HeaderLines.line(name = TRANSFER_ENCODING, value = BASE64),
        ),
        body = Base64.Mime.encode(inline.content.toByteArray()),
    )

    private fun nameOf(name: String): String {
        if (HeaderEncoding.isPlain(name)) return HeaderEncoding.quoted(name)
        return HeaderEncoding.quoted(HeaderEncoding.unstructured(name))
    }

    private fun filenameOf(name: String): String {
        if (HeaderEncoding.isPlain(name)) return "filename=" + HeaderEncoding.quoted(name)
        return "filename*=UTF-8''" + ParameterEncoding.percentEncoded(name)
    }

    private companion object {
        private const val MIXED: String = "mixed"
        private const val ALTERNATIVE: String = "alternative"
        private const val RELATED: String = "related"
        private const val CONTENT_TYPE: String = "Content-Type"
        private const val CONTENT_ID: String = "Content-ID"
        private const val DISPOSITION: String = "Content-Disposition"
        private const val TRANSFER_ENCODING: String = "Content-Transfer-Encoding"
        private const val QUOTED_PRINTABLE: String = "quoted-printable"
        private const val BASE64: String = "base64"
        private const val INLINE: String = "inline"
    }
}
