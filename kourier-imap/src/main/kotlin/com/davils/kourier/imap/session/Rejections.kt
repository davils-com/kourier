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
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.ImapResponse
import com.davils.kourier.imap.protocol.ImapResponseCode

internal object Rejections {
    private val byCode: Map<String, (ImapMailboxName) -> ImapFailure> = mapOf(
        ImapResponseCode.NONEXISTENT to ImapFailure::MailboxNotFound,
        ImapResponseCode.ALREADY_EXISTS to ImapFailure::MailboxExists,
        ImapResponseCode.TRY_CREATE to ImapFailure::MailboxNotFound,
    )

    fun of(response: ImapResponse, mailbox: ImapMailboxName? = null): ImapFailure {
        val factory = response.code?.let { code -> byCode[code.name] }
        if (factory == null || mailbox == null) return ImapFailure.CommandRejected(response)
        return factory(mailbox)
    }
}
