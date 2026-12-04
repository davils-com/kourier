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

package com.davils.kourier.imap.session

import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.ImapProtocolException

internal object Selections {
    private const val UIDVALIDITY: String = "UIDVALIDITY"

    fun of(mailbox: ImapMailboxName, result: CommandResult): Selection {
        val validity = result.codes(UIDVALIDITY).firstNotNullOfOrNull(String::toLongOrNull)
            ?: throw ImapProtocolException("The server selected $mailbox without a uid validity")
        return Selection(mailbox, ImapUidValidity(validity))
    }
}
