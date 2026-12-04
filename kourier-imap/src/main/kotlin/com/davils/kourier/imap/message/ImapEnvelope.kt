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

package com.davils.kourier.imap.message

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.imap.internal.orNone
import kotlin.time.Instant

/**
 * The envelope of a message, its main headers as the server parsed them.
 *
 * @property date the date of the message, or null.
 * @property subject the subject.
 * @property from the author of the mail.
 * @property sender the sender, if it differs from the author, or null.
 * @property replyTo where replies go.
 * @property to the primary recipients.
 * @property cc the recipients who get a copy.
 * @property bcc the hidden recipients; they are never written into the mail.
 * @property inReplyTo the message id this message replies to, or null.
 * @property messageId the message id of the mail, without angle brackets.
 * @since 1.0.0
 */
public class ImapEnvelope(
    /**
     * The date of the message, or null.
     *
     * @since 1.0.0
     */
    public val date: Instant?,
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
     * The sender, if it differs from the author, or null.
     *
     * @since 1.0.0
     */
    public val sender: List<MailAddress>,
    /**
     * Where replies go.
     *
     * @since 1.0.0
     */
    public val replyTo: List<MailAddress>,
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
     * The hidden recipients; they are never written into the mail.
     *
     * @since 1.0.0
     */
    public val bcc: List<MailAddress>,
    /**
     * The message id this message replies to, or null.
     *
     * @since 1.0.0
     */
    public val inReplyTo: String?,
    /**
     * The message id of the mail, without angle brackets.
     *
     * @since 1.0.0
     */
    public val messageId: String?,
) {
    private val identity: List<Any?>
        get() = listOf(
            date,
            subject,
            from,
            sender,
            replyTo,
            to,
            cc,
            bcc,
            inReplyTo,
            messageId,
        )

    override fun equals(other: Any?): Boolean = other is ImapEnvelope && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String =
        "ImapEnvelope(date=${date.orNone()}, subject=${subject.orNone()}, from=$from, sender=$sender, replyTo=$replyTo, to=$to, cc=$cc, bcc=$bcc, inReplyTo=${inReplyTo.orNone()}, messageId=${messageId.orNone()})"
}
