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

package com.davils.kourier.imap.mime

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.imap.internal.orNone
import kotlin.time.Instant

/**
 * A message parsed into its headers, bodies, attachments and inline parts.
 *
 * @property headers the headers.
 * @property subject the subject.
 * @property from the author of the mail.
 * @property to the primary recipients.
 * @property cc the recipients who get a copy.
 * @property replyTo where replies go.
 * @property date the date of the message, or null.
 * @property messageId the message id of the mail, without angle brackets.
 * @property inReplyTo the message id this message replies to, or null.
 * @property text the plain text body, decoded, or null if the message has none.
 * @property html the HTML body, or null.
 * @property attachments the attachments.
 * @property inlines the inline parts, referred to by content id from the HTML body.
 * @since 1.0.0
 */
@Suppress("LongParameterList")
public class ImapMail(
    /**
     * The headers.
     *
     * @since 1.0.0
     */
    public val headers: ImapHeaders,
    /**
     * The subject.
     *
     * @since 1.0.0
     */
    public val subject: String?,
    /**
     * The author of the mail.
     *
     * @since 1.0.0
     */
    public val from: List<MailAddress>,
    /**
     * The primary recipients.
     *
     * @since 1.0.0
     */
    public val to: List<MailAddress>,
    /**
     * The recipients who get a copy.
     *
     * @since 1.0.0
     */
    public val cc: List<MailAddress>,
    /**
     * Where replies go.
     *
     * @since 1.0.0
     */
    public val replyTo: List<MailAddress>,
    /**
     * The date of the message, or null.
     *
     * @since 1.0.0
     */
    public val date: Instant?,
    /**
     * The message id of the mail, without angle brackets.
     *
     * @since 1.0.0
     */
    public val messageId: String?,
    /**
     * The message id this message replies to, or null.
     *
     * @since 1.0.0
     */
    public val inReplyTo: String?,
    /**
     * The plain text body, or null.
     *
     * @since 1.0.0
     */
    public val text: String?,
    /**
     * The HTML body, or null.
     *
     * @since 1.0.0
     */
    public val html: String?,
    /**
     * The attachments.
     *
     * @since 1.0.0
     */
    public val attachments: List<ImapAttachment>,
    /**
     * The inline parts, referred to by content id from the HTML body.
     *
     * @since 1.0.0
     */
    public val inlines: List<ImapInline>,
) {
    private val identity: List<Any?>
        get() = listOf(
            headers,
            subject,
            from,
            to,
            cc,
            replyTo,
            date,
            messageId,
            inReplyTo,
            text,
            html,
            attachments,
            inlines,
        )

    override fun equals(other: Any?): Boolean = other is ImapMail && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String =
        "ImapMail(headers=$headers, subject=${subject.orNone()}, from=$from, to=$to, cc=$cc, replyTo=$replyTo, date=${date.orNone()}, messageId=${messageId.orNone()}, inReplyTo=${inReplyTo.orNone()}, text=${text.orNone()}, html=${html.orNone()}, attachments=$attachments, inlines=$inlines)"
}
