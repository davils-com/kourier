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

package com.davils.kourier.imap.fixture

import com.davils.kourier.imap.ImapClient
import com.davils.kourier.imap.ImapMailbox
import com.davils.kourier.imap.mailbox.ImapMailboxName
import java.util.UUID

private const val SUFFIX_LENGTH: Int = 12

internal fun uniqueName(prefix: String): ImapMailboxName {
    val unique = UUID.randomUUID().toString()
    val suffix = unique.take(SUFFIX_LENGTH)
    return ImapMailboxName("$prefix-$suffix")
}

internal suspend fun ImapClient.freshMailbox(prefix: String = "test"): ImapMailbox {
    val name = uniqueName(prefix)
    create(name)
    return mailbox(name)
}

internal suspend fun ImapClient.names(): List<ImapMailboxName> {
    val listed = mailboxes().valueOrNull
    return listed.orEmpty().map { info -> info.name }
}
