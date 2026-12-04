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

import kotlinx.io.bytestring.ByteString

/**
 * The defaults of test messages.
 *
 * @since 1.0.0
 */
public object TestImapMessages {
    /**
     * The default author.
     *
     * @since 1.0.0
     */
    public const val FROM: String = "kourier@example.com"

    /**
     * The default recipient.
     *
     * @since 1.0.0
     */
    public const val TO: String = "ops@example.com"

    /**
     * The default subject.
     *
     * @since 1.0.0
     */
    public const val SUBJECT: String = "kourier test message"

    /**
     * The default text body.
     *
     * @since 1.0.0
     */
    public const val TEXT: String = "This message was written by a test."

    /**
     * The default message id.
     *
     * @since 1.0.0
     */
    public const val MESSAGE_ID: String = "test@example.com"
}

/**
 * Builds a raw test message of RFC 5322 with valid MIME, ready to append.
 *
 * @param block describes it.
 * @return the raw message.
 * @since 1.0.0
 */
public fun testImapMessage(block: TestImapMessageBuilder.() -> Unit = {}): ByteString {
    val builder = TestImapMessageBuilder()
    builder.block()
    return builder.build()
}
