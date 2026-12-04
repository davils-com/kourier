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

package com.davils.kourier.imap.action.response

import com.davils.kourier.imap.codec.ModifiedUtf7
import com.davils.kourier.imap.mailbox.ImapMailboxInfo
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.mailbox.ImapMailboxStatus
import com.davils.kourier.imap.mailbox.ImapSpecialUse
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.response.ServerResponse
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.items
import com.davils.kourier.imap.protocol.value.textOrNull
import com.davils.kourier.imap.protocol.value.valueAt

internal object MailboxResponses {
    private const val STATUS: String = "STATUS"
    private const val MESSAGES: String = "MESSAGES"
    private const val UNSEEN: String = "UNSEEN"
    private const val UID_NEXT: String = "UIDNEXT"
    private const val UID_VALIDITY: String = "UIDVALIDITY"
    private const val NO_SELECT: String = "\\NOSELECT"
    private const val NON_EXISTENT: String = "\\NONEXISTENT"
    private const val HAS_CHILDREN: String = "\\HASCHILDREN"
    private const val HAS_NO_CHILDREN: String = "\\HASNOCHILDREN"
    private const val ATTRIBUTES: Int = 0
    private const val DELIMITER: Int = 1
    private const val NAME: Int = 2
    private const val STATUS_ITEMS_INDEX: Int = 1
    private val SPECIAL_USES: Map<String, ImapSpecialUse> =
        ImapSpecialUse.entries.associateBy { use -> use.attribute.uppercase() }

    fun infoOf(data: ServerResponse.Data): ImapMailboxInfo {
        val values = data.values
        val attributes = values.valueAt(ATTRIBUTES).items()
        val named = attributes.mapNotNull(ImapValue::textOrNull)
        val upper = named.mapTo(mutableSetOf(), String::uppercase)
        val raw = values.valueAt(NAME).textOrNull() ?: throw ImapProtocolException("The server listed no name")
        val delimiter = values.valueAt(DELIMITER).textOrNull()
        return ImapMailboxInfo(
            name = ImapMailboxName(ModifiedUtf7.decode(raw)),
            delimiter = delimiter?.firstOrNull(),
            specialUse = upper.firstNotNullOfOrNull(SPECIAL_USES::get),
            isSelectable = NO_SELECT !in upper && NON_EXISTENT !in upper,
            hasChildren = childrenOf(upper),
        )
    }

    private fun childrenOf(attributes: Set<String>): Boolean? {
        if (HAS_CHILDREN in attributes) return true
        return false.takeIf { HAS_NO_CHILDREN in attributes }
    }

    fun statusOf(name: ImapMailboxName, result: CommandResult): ImapMailboxStatus {
        val data = result.data(STATUS).lastOrNull()
        val fields = data?.values.orEmpty()
        val list = fields.getOrNull(STATUS_ITEMS_INDEX)
        val items = list?.items().orEmpty()
        val pairs = items.chunked(2)
        val values = pairs.filter { pair -> pair.size == 2 }.associate { (key, value) -> keyOf(key) to numberOf(value) }
        return ImapMailboxStatus(
            name = name,
            messages = required(values, MESSAGES),
            unseen = required(values, UNSEEN),
            uidNext = ImapUid(required(values, UID_NEXT)),
            uidValidity = ImapUidValidity(required(values, UID_VALIDITY)),
        )
    }

    private fun keyOf(value: ImapValue): String {
        val text = value.textOrNull().orEmpty()
        return text.uppercase()
    }

    private fun numberOf(value: ImapValue): Long? = value.textOrNull()?.toLongOrNull()

    private fun required(values: Map<String, Long?>, key: String): Long =
        values[key] ?: throw ImapProtocolException("The server sent no $key")
}
