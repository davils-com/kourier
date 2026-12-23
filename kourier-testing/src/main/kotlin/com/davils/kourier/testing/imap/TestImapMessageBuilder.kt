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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kourier.core.content.ContentType
import kotlinx.io.bytestring.ByteString
import kotlin.io.encoding.Base64
import kotlin.time.Instant

/**
 * Configures a test message; see [testImapMessage].
 *
 * @since 1.0.0
 */
@DavilsDsl
public class TestImapMessageBuilder internal constructor() {
    private val headers = mutableListOf<Pair<String, String>>()

    private val attachments = mutableListOf<TestImapAttachment>()

    /**
     * The author.
     *
     * @since 1.0.0
     */
    public var from: String = TestImapMessages.FROM

    /**
     * The recipients.
     *
     * @since 1.0.0
     */
    public var to: List<String> = listOf(TestImapMessages.TO)

    /**
     * The recipients who get a copy.
     *
     * @since 1.0.0
     */
    public var cc: List<String> = emptyList()

    /**
     * The subject.
     *
     * @since 1.0.0
     */
    public var subject: String = TestImapMessages.SUBJECT

    /**
     * The plain text body.
     *
     * @since 1.0.0
     */
    public var text: String = TestImapMessages.TEXT

    /**
     * The HTML body, or null.
     *
     * @since 1.0.0
     */
    public var html: String? = null

    /**
     * The date.
     *
     * @since 1.0.0
     */
    public var date: Instant = DEFAULT_DATE

    /**
     * The message id.
     *
     * @since 1.0.0
     */
    public var messageId: String = TestImapMessages.MESSAGE_ID

    /**
     * Adds a header.
     *
     * @param name the name of the header.
     * @param value the value of the header; it must be a single line.
     * @since 1.0.0
     */
    public fun header(name: String, value: String) {
        headers += name to value
    }

    /**
     * Attaches a file.
     *
     * @param filename the file name.
     * @param content the bytes.
     * @param type the media type.
     * @since 1.0.0
     */
    public fun attach(filename: String, content: ByteString, type: ContentType = ContentType.OCTET_STREAM) {
        attachments += TestImapAttachment(filename, type, content)
    }

    internal fun build(): ByteString {
        val head = listOfNotNull(
            "From: $from",
            "To: ${to.joinToString(", ")}",
            cc.takeIf { addresses -> addresses.isNotEmpty() }?.let { addresses ->
                "Cc: ${addresses.joinToString(
                    ", ",
                )}"
            },
            "Subject: ${encodedWord(subject)}",
            "Date: ${RenderedDates.format(date)}",
            "Message-ID: <$messageId>",
            "MIME-Version: 1.0",
        ) +
            headers.map { (name, value) -> "$name: $value" }
        val body = bodyOf()
        return ByteString((head + body).joinToString(separator = CRLF, postfix = CRLF).encodeToByteArray())
    }

    private fun bodyOf(): List<String> {
        val parts = listOf(
            textPart(type = PLAIN, content = text),
        ) +
            listOfNotNull(html?.let { markup -> textPart(type = HTML, content = markup) })
        val leaves = parts + attachments.map(::attachmentPart)
        if (leaves.size == 1) return leaves.single()
        val boundary = "kourier-test-boundary"
        val children = leaves.flatMap { part -> listOf("", "--$boundary") + part }
        return buildList {
            add("Content-Type: multipart/mixed; boundary=\"$boundary\"")
            addAll(children)
            add("")
            add("--$boundary--")
        }
    }

    private fun textPart(type: String, content: String): List<String> = listOf(
        "Content-Type: $type; charset=utf-8",
        "Content-Transfer-Encoding: base64",
        "",
    ) +
        encoded(content.encodeToByteArray())

    private fun attachmentPart(attachment: TestImapAttachment): List<String> = listOf(
        "Content-Type: ${attachment.type}; name=\"${attachment.filename}\"",
        "Content-Disposition: attachment; filename=\"${attachment.filename}\"",
        "Content-Transfer-Encoding: base64",
        "",
    ) +
        encoded(attachment.content.toByteArray())

    private fun encoded(bytes: ByteArray): List<String> = Base64.encode(bytes).chunked(LINE)

    private fun encodedWord(text: String): String {
        if (text.all { character -> character.code < ASCII_LIMIT }) return text
        return "=?UTF-8?B?${Base64.encode(text.encodeToByteArray())}?="
    }

    private companion object {
        private const val CRLF: String = "\r\n"
        private const val LINE: Int = 76
        private const val ASCII_LIMIT: Int = 0x80
        private const val PLAIN: String = "text/plain"
        private const val HTML: String = "text/html"
        private val DEFAULT_DATE: Instant = Instant.parse("2026-11-10T08:30:00Z")
    }
}
