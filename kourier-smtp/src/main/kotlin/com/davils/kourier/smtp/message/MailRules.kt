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

import com.davils.kore.core.validation.ValidationScope
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.core.content.ContentType
import kotlin.reflect.KProperty

private const val SAFE_TEXT: String = "must not break the line"

internal fun ValidationScope.checkAddress(property: KProperty<*>, address: MailAddress) {
    within(property) { checkAddress(address) }
}

internal fun ValidationScope.checkAddress(address: MailAddress) {
    if (!MailAddress(address.address).isValid) {
        fail(MailAddress::address, "is not a mail address: '${address.address}'", INVALID_ADDRESS)
    }
    if (HeaderText.isSafe(address.name.orEmpty())) return
    fail(MailAddress::name, SAFE_TEXT, MailViolationCodes.HEADER_INJECTION)
}

internal fun ValidationScope.checkAttachment(attachment: MailAttachment) {
    checkType(MailAttachment::type, attachment.type)
    if (attachment.name.isNotBlank() && HeaderText.isSafe(attachment.name)) return
    fail(MailAttachment::name, "must be a single line that is not blank", INVALID_ATTACHMENT)
}

internal fun ValidationScope.checkInline(inline: MailInline) {
    checkType(MailInline::type, inline.type)
    if (MessageIdSyntax.isContentId(inline.contentId)) return
    fail(MailInline::contentId, "is not a content id: '${inline.contentId}'", INVALID_CONTENT_ID)
}

internal fun ValidationScope.checkHeader(header: MailHeader) {
    if (!HeaderText.isName(header.name)) {
        fail(MailHeader::name, "is not a header name: '${header.name}'", MailViolationCodes.INVALID_HEADER)
    }
    if (HeaderText.isReserved(header.name)) {
        fail(MailHeader::name, "is set by the client: '${header.name}'", MailViolationCodes.RESERVED_HEADER)
    }
    if (HeaderText.isSafe(header.value)) return
    fail(MailHeader::value, SAFE_TEXT, MailViolationCodes.HEADER_INJECTION)
}

private fun ValidationScope.checkType(property: KProperty<*>, type: ContentType) {
    if (type.isValid) return
    fail(property, "is not a content type: '$type'", MailViolationCodes.INVALID_CONTENT_TYPE)
}

private val INVALID_ADDRESS = MailViolationCodes.INVALID_ADDRESS
private val INVALID_ATTACHMENT = MailViolationCodes.INVALID_ATTACHMENT
private val INVALID_CONTENT_ID = MailViolationCodes.INVALID_CONTENT_ID
