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

package com.davils.kourier.testing.smtp

import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.message.MailBuilder
import com.davils.kourier.smtp.message.mail

/**
 * The defaults of test mails.
 *
 * @since 1.0.0
 */
public object TestMails {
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
    public const val SUBJECT: String = "kourier test mail"

    /**
     * The default text body.
     *
     * @since 1.0.0
     */
    public const val TEXT: String = "This mail was sent by a test."

    /**
     * The default message id.
     *
     * @since 1.0.0
     */
    public const val MESSAGE_ID: String = "test@example.com"
}

/**
 * Builds a valid test mail with the defaults of [TestMails], changed by [block].
 *
 * @param block describes it.
 * @return the mail.
 * @since 1.0.0
 */
public fun testMail(block: MailBuilder.() -> Unit = {}): Mail = mail {
    from(TestMails.FROM)
    to(TestMails.TO)
    subject = TestMails.SUBJECT
    text = TestMails.TEXT
    block()
}
