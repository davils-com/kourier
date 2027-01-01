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

package com.davils.kourier.smtp.message

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kourier.core.address.MailAddress

/**
 * A mail to send, built and validated by [mail]. It is immutable and safe to share.
 *
 * @since 1.0.0
 */
public class Mail internal constructor(builder: MailBuilder, internal val isDraft: Boolean = false) :
    Validatable {
    private val declaredFrom: MailAddress? = builder.declaredFrom

    /**
     * The author of the mail.
     *
     * @since 1.0.0
     */
    public val from: MailAddress get() = checkNotNull(declaredFrom) { "The mail was not validated" }

    /**
     * The sender, if it differs from the author, or null.
     *
     * @since 1.0.0
     */
    public val sender: MailAddress? = builder.declaredSender

    /**
     * Where replies go.
     *
     * @since 1.0.0
     */
    public val replyTo: List<MailAddress> = builder.declaredReplyTo.toList()

    /**
     * The primary recipients.
     *
     * @since 1.0.0
     */
    public val to: List<MailAddress> = builder.declaredTo.toList()

    /**
     * The recipients who get a copy.
     *
     * @since 1.0.0
     */
    public val cc: List<MailAddress> = builder.declaredCc.toList()

    /**
     * The hidden recipients; they are never written into the mail.
     *
     * @since 1.0.0
     */
    public val bcc: List<MailAddress> = builder.declaredBcc.toList()

    /**
     * The subject.
     *
     * @since 1.0.0
     */
    public val subject: String = builder.subject

    /**
     * The plain text body, or null.
     *
     * @since 1.0.0
     */
    public val text: String? = builder.text

    /**
     * The HTML body, or null.
     *
     * @since 1.0.0
     */
    public val html: String? = builder.html

    /**
     * The priority.
     *
     * @since 1.0.0
     */
    public val priority: MailPriority = builder.priority

    /**
     * The message id without angle brackets, or null to have one generated.
     *
     * @since 1.0.0
     */
    public val messageId: String? = builder.messageId

    /**
     * The attachments.
     *
     * @since 1.0.0
     */
    public val attachments: List<MailAttachment> = builder.declaredAttachments.toList()

    /**
     * The inline parts, referred to by content id from the HTML body.
     *
     * @since 1.0.0
     */
    public val inlines: List<MailInline> = builder.declaredInlines.toList()

    /**
     * The headers.
     *
     * @since 1.0.0
     */
    public val headers: List<MailHeader> = builder.declaredHeaders.toList()

    /**
     * Every recipient of the envelope: [to], [cc] and [bcc], without duplicates.
     *
     * @since 1.0.0
     */
    public val recipients: List<MailAddress>
        get() {
            val addressed = buildList {
                addAll(to)
                addAll(cc)
                addAll(bcc)
            }
            return addressed.distinctBy { recipient -> recipient.address }
        }

    override fun ValidationScope.validate() {
        checkFrom()
        sender?.let { address -> checkAddress(::sender, address) }
        each(::replyTo, replyTo) { address -> checkAddress(address) }
        each(::to, to) { address -> checkAddress(address) }
        each(::cc, cc) { address -> checkAddress(address) }
        each(::bcc, bcc) { address -> checkAddress(address) }
        checkContent()
        each(::attachments, attachments) { attachment -> checkAttachment(attachment) }
        each(::inlines, inlines) { inline -> checkInline(inline) }
        checkContentIds()
        each(::headers, headers) { header -> checkHeader(header) }
        checkMessageId()
    }

    override fun toString(): String =
        "Mail(from=${declaredFrom ?: NOBODY}, recipients=${recipients.size}, subject=$subject)"

    private fun ValidationScope.checkFrom() {
        val declared = declaredFrom
        if (declared == null) {
            fail(::from, "is required", ViolationCode.REQUIRED)
            return
        }
        checkAddress(::from, declared)
    }

    private fun ValidationScope.checkContent() {
        if (recipients.isEmpty() && !isDraft) fail(::to, "needs at least one recipient in to, cc or bcc", NO_RECIPIENT)
        if (!HeaderText.isSafe(subject)) fail(::subject, "must not break the line", HEADER_INJECTION)
        if (text != null || html != null) return
        fail(::text, "needs a text or an html body", MailViolationCodes.NO_BODY)
    }

    private fun ValidationScope.checkContentIds() {
        val ids = inlines.map { inline -> inline.contentId }
        if (ids.size == ids.toSet().size) return
        fail(::inlines, "must not repeat a content id", ViolationCode.DUPLICATE)
    }

    private fun ValidationScope.checkMessageId() {
        val declared = messageId ?: return
        if (MessageIdSyntax.isValid(declared)) return
        fail(::messageId, "must look like local@domain, but was '$declared'", MailViolationCodes.INVALID_MESSAGE_ID)
    }

    private companion object {
        private const val NOBODY: String = "none"
        private val NO_RECIPIENT: ViolationCode = MailViolationCodes.NO_RECIPIENT
        private val HEADER_INJECTION: ViolationCode = MailViolationCodes.HEADER_INJECTION
    }
}
