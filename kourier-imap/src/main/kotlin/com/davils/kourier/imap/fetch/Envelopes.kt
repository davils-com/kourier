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

package com.davils.kourier.imap.fetch

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.imap.message.ImapEnvelope
import com.davils.kourier.imap.mime.codec.EncodedWords
import com.davils.kourier.imap.mime.header.AddressList
import com.davils.kourier.imap.mime.header.MailDates
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.items
import com.davils.kourier.imap.protocol.value.textOrNull
import com.davils.kourier.imap.protocol.value.valueAt

internal object Envelopes {
    private const val DATE: Int = 0
    private const val SUBJECT: Int = 1
    private const val FROM: Int = 2
    private const val SENDER: Int = 3
    private const val REPLY_TO: Int = 4
    private const val TO: Int = 5
    private const val CC: Int = 6
    private const val BCC: Int = 7
    private const val IN_REPLY_TO: Int = 8
    private const val MESSAGE_ID: Int = 9
    private const val NAME: Int = 0
    private const val MAILBOX: Int = 2
    private const val HOST: Int = 3

    fun of(value: ImapValue): ImapEnvelope {
        val fields = value.items()
        return ImapEnvelope(
            date = MailDates.parse(textAt(fields, DATE)),
            subject = textAt(fields, SUBJECT)?.let(EncodedWords::decode),
            from = addressesOf(fields.valueAt(FROM)),
            sender = addressesOf(fields.valueAt(SENDER)),
            replyTo = addressesOf(fields.valueAt(REPLY_TO)),
            to = addressesOf(fields.valueAt(TO)),
            cc = addressesOf(fields.valueAt(CC)),
            bcc = addressesOf(fields.valueAt(BCC)),
            inReplyTo = textAt(fields, IN_REPLY_TO)?.let(::identifier),
            messageId = textAt(fields, MESSAGE_ID)?.let(::identifier),
        )
    }

    private fun addressesOf(value: ImapValue): List<MailAddress> = value.items().mapNotNull(::addressOf)

    private fun addressOf(value: ImapValue): MailAddress? {
        val parts = value.items()
        val mailbox = parts.valueAt(MAILBOX).textOrNull()
        val host = parts.valueAt(HOST).textOrNull()
        if (mailbox == null || host == null) return null
        val name = textAt(parts, NAME)?.let(AddressList::phraseOf)
        return MailAddress("$mailbox@$host", name)
    }

    private fun textAt(values: List<ImapValue>, index: Int): String? = values.valueAt(index).textOrNull()

    private fun identifier(text: String): String = text.trim().removeSurrounding(prefix = "<", suffix = ">")
}
