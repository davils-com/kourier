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

import com.davils.kourier.imap.codec.UidSets
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.protocol.CommandResult

internal object CodeResponses {
    private const val COPYUID: String = "COPYUID"
    private const val APPENDUID: String = "APPENDUID"
    private const val VALIDITY: Int = 0
    private const val APPENDED_UID: Int = 1
    private const val COPIED_UIDS: Int = 2

    fun copiedOf(result: CommandResult): ImapMessageSet? {
        val parts = codeParts(result, COPYUID)
        val validity = parts.getOrNull(VALIDITY)?.toLongOrNull()
        val targets = parts.getOrNull(COPIED_UIDS)
        if (validity == null || targets == null) return null
        return ImapMessageSet(ImapUidValidity(validity), UidSets.parse(targets))
    }

    fun appendedOf(result: CommandResult): ImapMessageRef? {
        val parts = codeParts(result, APPENDUID)
        val validity = parts.getOrNull(VALIDITY)?.toLongOrNull()
        val uid = parts.getOrNull(APPENDED_UID)?.toLongOrNull()
        if (validity == null || uid == null) return null
        return ImapMessageRef(ImapUidValidity(validity), ImapUid(uid))
    }

    private fun codeParts(result: CommandResult, name: String): List<String> {
        val text = result.codes(name).lastOrNull()
        return text?.split(' ').orEmpty()
    }
}
