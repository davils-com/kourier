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

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.Builder
import com.davils.kore.core.validation.report.ValidationReport
import com.davils.kore.core.validation.validate
import com.davils.kore.core.validation.validateOrThrow
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.content.ContentType
import kotlinx.io.bytestring.ByteString

/**
 * Configures a [Mail]; see [mail]. A mail needs an author, at least one recipient and a text or HTML body.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class MailBuilder internal constructor() : Builder<Mail> {
    internal var declaredFrom: MailAddress? = null

    internal var declaredSender: MailAddress? = null

    internal val declaredReplyTo: MutableList<MailAddress> = mutableListOf()

    internal val declaredTo: MutableList<MailAddress> = mutableListOf()

    internal val declaredCc: MutableList<MailAddress> = mutableListOf()

    internal val declaredBcc: MutableList<MailAddress> = mutableListOf()

    internal val declaredAttachments: MutableList<MailAttachment> = mutableListOf()

    internal val declaredInlines: MutableList<MailInline> = mutableListOf()

    internal val declaredHeaders: MutableList<MailHeader> = mutableListOf()

    /**
     * The subject; empty by default.
     *
     * @since 1.0.0
     */
    public var subject: String = ""

    /**
     * The plain text body, or null.
     *
     * @since 1.0.0
     */
    public var text: String? = null

    /**
     * The HTML body, or null.
     *
     * @since 1.0.0
     */
    public var html: String? = null

    /**
     * The priority; normal by default.
     *
     * @since 1.0.0
     */
    public var priority: MailPriority = MailPriority.Normal

    /**
     * The message id without angle brackets, or null to have one generated.
     *
     * @since 1.0.0
     */
    public var messageId: String? = null

    /**
     * Sets the author of the mail.
     *
     * @param address the mail address, such as `jane@example.com`; checked when the mail is built.
     * @param name the display name, or null for none; it must be a single line.
     * @since 1.0.0
     */
    public fun from(address: String, name: String? = null) {
        declaredFrom = MailAddress(address, name)
    }

    /**
     * Sets the sender, the mailbox that sends the mail on behalf of the author.
     *
     * @param address the mail address, such as `jane@example.com`; checked when the mail is built.
     * @param name the display name, or null for none; it must be a single line.
     * @since 1.0.0
     */
    public fun sender(address: String, name: String? = null) {
        declaredSender = MailAddress(address, name)
    }

    /**
     * Adds an address replies go to.
     *
     * @param address the mail address, such as `jane@example.com`; checked when the mail is built.
     * @param name the display name, or null for none; it must be a single line.
     * @since 1.0.0
     */
    public fun replyTo(address: String, name: String? = null) {
        declaredReplyTo += MailAddress(address, name)
    }

    /**
     * Adds a primary recipient.
     *
     * @param address the mail address, such as `jane@example.com`; checked when the mail is built.
     * @param name the display name, or null for none; it must be a single line.
     * @since 1.0.0
     */
    public fun to(address: String, name: String? = null) {
        declaredTo += MailAddress(address, name)
    }

    /**
     * Adds a recipient who gets a copy.
     *
     * @param address the mail address, such as `jane@example.com`; checked when the mail is built.
     * @param name the display name, or null for none; it must be a single line.
     * @since 1.0.0
     */
    public fun cc(address: String, name: String? = null) {
        declaredCc += MailAddress(address, name)
    }

    /**
     * Adds a hidden recipient.
     *
     * @param address the mail address, such as `jane@example.com`; checked when the mail is built.
     * @param name the display name, or null for none; it must be a single line.
     * @since 1.0.0
     */
    public fun bcc(address: String, name: String? = null) {
        declaredBcc += MailAddress(address, name)
    }

    /**
     * Attaches a file.
     *
     * @param name the file name shown to the recipient.
     * @param content the bytes.
     * @param type the media type.
     * @since 1.0.0
     */
    public fun attach(name: String, content: ByteString, type: ContentType) {
        declaredAttachments += MailAttachment(name, content, type)
    }

    /**
     * Adds an inline part that the HTML body refers to with `cid:` and [contentId].
     *
     * @param contentId the content id, without angle brackets.
     * @param content the bytes.
     * @param type the media type.
     * @since 1.0.0
     */
    public fun inline(contentId: String, content: ByteString, type: ContentType) {
        declaredInlines += MailInline(contentId, content, type)
    }

    /**
     * Adds a header of your own; headers Kourier sets itself are refused.
     *
     * @param name the field name of the header.
     * @param value the value of the header; it must be a single line.
     * @since 1.0.0
     */
    public fun header(name: String, value: String) {
        declaredHeaders += MailHeader(name, value)
    }

    /**
     * Checks the mail without building it.
     *
     * @return the report of every problem.
     * @since 1.0.0
     */
    public fun validate(): ValidationReport = Mail(this).validate(SUBJECT)

    override fun build(): Mail = Mail(this).validateOrThrow(SUBJECT)

    internal fun buildDraft(): Mail = Mail(builder = this, isDraft = true).validateOrThrow(SUBJECT)

    private companion object {
        private const val SUBJECT: String = "mail"
    }
}
