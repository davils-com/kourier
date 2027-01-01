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

package com.davils.kourier.smtp.mime

import com.davils.kore.core.random.Entropy
import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.message.MailPriority
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.toJavaInstant

internal class MailRenderer(private val clock: Clock, private val entropy: Entropy) {
    private val body = MimeBody(::boundary)

    fun render(mail: Mail): RenderedMail {
        val addresses = buildList {
            addAll(mail.recipients)
            addAll(listOfNotNull(mail.from, mail.sender))
            addAll(mail.replyTo)
        }
        val isInternational = addresses.any { address -> address.isInternational }
        val messageId = mail.messageId ?: generatedId(mail.from)
        val headers = headersOf(mail, messageId, isInternational).joinToString(CRLF)
        val content = MimeText.of(body.of(mail))
        return RenderedMail(
            messageId = messageId,
            reversePath = AddressPaths.pathOf(mail.sender ?: mail.from, isInternational),
            recipients = mail.recipients,
            isInternational = isInternational,
            data = (headers + CRLF + content + CRLF).encodeToByteArray(),
        )
    }

    private fun headersOf(mail: Mail, messageId: String, isInternational: Boolean): List<String> {
        val mailbox = { address: MailAddress -> AddressPaths.mailboxOf(address, isInternational) }
        val list = { addresses: List<MailAddress> -> addresses.joinToString(", ", transform = mailbox) }
        val standard = listOfNotNull(
            HeaderLines.line(name = "Date", value = dateOf()),
            HeaderLines.line(name = "From", value = mailbox(mail.from)),
            mail.sender?.let { sender -> HeaderLines.line(name = "Sender", value = mailbox(sender)) },
            mail.replyTo.takeIf { it.isNotEmpty() }?.let { addresses ->
                HeaderLines.line(
                    name = "Reply-To",
                    value = list(addresses),
                )
            },
            mail.to.takeIf { it.isNotEmpty() }?.let { addresses ->
                HeaderLines.line(
                    name = "To",
                    value = list(addresses),
                )
            },
            mail.cc.takeIf { it.isNotEmpty() }?.let { addresses ->
                HeaderLines.line(
                    name = "Cc",
                    value = list(addresses),
                )
            },
            mail.bcc.takeIf { it.isNotEmpty() && mail.isDraft }?.let { addresses ->
                HeaderLines.line(
                    name = "Bcc",
                    value = list(addresses),
                )
            },
            HeaderLines.line(name = "Message-ID", value = "<$messageId>"),
            HeaderLines.line(name = "Subject", value = HeaderEncoding.unstructured(mail.subject)),
            HeaderLines.line(name = "MIME-Version", value = "1.0"),
        )
        val custom = mail.headers.map { header ->
            HeaderLines.line(name = header.name, value = HeaderEncoding.unstructured(header.value))
        }
        return buildList {
            addAll(standard)
            addAll(priorityOf(mail.priority))
            addAll(custom)
        }
    }

    private fun priorityOf(priority: MailPriority): List<String> = when (priority) {
        MailPriority.High -> listOf("X-Priority: 1 (Highest)", "Importance: high")
        MailPriority.Normal -> emptyList()
        MailPriority.Low -> listOf("X-Priority: 5 (Lowest)", "Importance: low")
    }

    private fun dateOf(): String {
        val now = clock.now()
        return date.format(now.toJavaInstant().atOffset(ZoneOffset.UTC))
    }

    private fun generatedId(from: MailAddress): String =
        entropy.nextBytes(ID_BYTES).toHexString() + "@" + AddressPaths.asciiDomainOf(from)

    private fun boundary(): String = BOUNDARY_PREFIX + entropy.nextBytes(BOUNDARY_BYTES).toHexString()

    private companion object {
        private const val ID_BYTES: Int = 16
        private const val BOUNDARY_BYTES: Int = 12
        private const val BOUNDARY_PREFIX: String = "=_kourier_"
        private val date: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", Locale.US)
    }
}
