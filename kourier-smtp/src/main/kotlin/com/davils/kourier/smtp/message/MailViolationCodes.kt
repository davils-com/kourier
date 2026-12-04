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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The violation codes a [Mail] reports when it is invalid; every code starts with `kourier.smtp.mail.`.
 *
 * @since 1.0.0
 */
public object MailViolationCodes {
    /**
     * An address is not a valid mail address.
     *
     * @since 1.0.0
     */
    public val INVALID_ADDRESS: ViolationCode = ViolationCode("kourier.invalid-address")

    /**
     * The mail has no recipient in To, Cc or Bcc.
     *
     * @since 1.0.0
     */
    public val NO_RECIPIENT: ViolationCode = ViolationCode("kourier.no-recipient")

    /**
     * The mail has neither a text nor an HTML body.
     *
     * @since 1.0.0
     */
    public val NO_BODY: ViolationCode = ViolationCode("kourier.no-body")

    /**
     * A header value holds a line break, which could inject headers.
     *
     * @since 1.0.0
     */
    public val HEADER_INJECTION: ViolationCode = ViolationCode("kourier.header-injection")

    /**
     * A header name is not a valid field name.
     *
     * @since 1.0.0
     */
    public val INVALID_HEADER: ViolationCode = ViolationCode("kourier.invalid-header")

    /**
     * A header is set by Kourier and cannot be set by hand.
     *
     * @since 1.0.0
     */
    public val RESERVED_HEADER: ViolationCode = ViolationCode("kourier.reserved-header")

    /**
     * A content type is not a valid media type.
     *
     * @since 1.0.0
     */
    public val INVALID_CONTENT_TYPE: ViolationCode = ViolationCode("kourier.invalid-content-type")

    /**
     * A content id is not valid.
     *
     * @since 1.0.0
     */
    public val INVALID_CONTENT_ID: ViolationCode = ViolationCode("kourier.invalid-content-id")

    /**
     * An attachment has an invalid name.
     *
     * @since 1.0.0
     */
    public val INVALID_ATTACHMENT: ViolationCode = ViolationCode("kourier.invalid-attachment")

    /**
     * The message id is not a valid message id.
     *
     * @since 1.0.0
     */
    public val INVALID_MESSAGE_ID: ViolationCode = ViolationCode("kourier.invalid-message-id")
}
