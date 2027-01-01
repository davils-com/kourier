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

import com.davils.kore.core.random.SecureEntropy
import com.davils.kourier.smtp.mime.MailRenderer
import kotlinx.io.bytestring.ByteString
import kotlin.time.Clock

/**
 * Builds a mail.
 *
 * @param block describes it.
 * @return the mail.
 * @since 1.0.0
 */
public fun mail(block: MailBuilder.() -> Unit): Mail {
    val builder = MailBuilder()
    builder.block()
    return builder.build()
}

/**
 * Renders a mail as an RFC 5322 message, such as to append a copy to the folder of sent mails over IMAP.
 *
 * ```
 * val sent = mail { messageId = id }
 * client.send(sent)
 * mailbox.append(sent.render(), flags = setOf(ImapFlag.SEEN))
 * ```
 *
 * The copy has the same `Message-ID` as the mail that was sent only if the mail names one. Blind copies stay out of it,
 * as they do when the mail is sent.
 *
 * @param clock the clock of the `Date` header.
 * @return the message with CRLF line ends.
 * @since 2.2.0
 */
public fun Mail.render(clock: Clock = Clock.System): ByteString {
    val renderer = MailRenderer(clock = clock, entropy = SecureEntropy)
    val rendered = renderer.render(this)
    return ByteString(rendered.data)
}
