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

package com.davils.kourier.imap

import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.mailbox.ImapMailboxStatus
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.watch.ImapChange
import kotlinx.coroutines.flow.Flow

/**
 * A mailbox of an IMAP account, handed out by [ImapClient.mailbox]. Every operation selects the mailbox on a pooled
 * session.
 *
 * @since 1.0.0
 */
public interface ImapMailbox :
    ImapMailboxReader,
    ImapMailboxWriter {
    /**
     * The name of the mailbox.
     *
     * @since 1.0.0
     */
    public val name: ImapMailboxName

    /**
     * Reads the number of messages, unseen messages and the UIDs of the mailbox.
     *
     * @return the status, or why it could not be read.
     * @since 1.0.0
     */
    public suspend fun status(): ImapResult<ImapMailboxStatus>

    /**
     * Watches the mailbox for new, removed and changed messages, with IDLE where the server offers it and by polling
     * otherwise. The flow reconnects after a lost connection and ends when the client drains or closes; it runs in the
     * collecting coroutine.
     *
     * @return the changes of the mailbox.
     * @since 1.0.0
     */
    public fun watch(): Flow<ImapChange>
}
