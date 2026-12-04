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
import com.davils.kourier.imap.message.ImapAppended
import com.davils.kourier.imap.message.ImapCopied
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.outcome.ImapResult
import kotlinx.io.bytestring.ByteString
import kotlin.time.Instant

/**
 * Changes the messages of a mailbox.
 *
 * @since 1.0.0
 */
public interface ImapMailboxWriter {
    /**
     * Adds flags to messages.
     *
     * @param set the messages.
     * @param flags the flags.
     * @return success, or why the flags could not be changed.
     * @since 1.0.0
     */
    public suspend fun addFlags(set: ImapMessageSet, flags: Set<ImapFlag>): ImapResult<Unit>

    /**
     * Removes flags from messages.
     *
     * @param set the messages.
     * @param flags the flags.
     * @return success, or why the flags could not be changed.
     * @since 1.0.0
     */
    public suspend fun removeFlags(set: ImapMessageSet, flags: Set<ImapFlag>): ImapResult<Unit>

    /**
     * Copies messages to another mailbox.
     *
     * @param set the messages.
     * @param target the target mailbox.
     * @return the copies, or why they could not be made.
     * @since 1.0.0
     */
    public suspend fun copy(set: ImapMessageSet, target: ImapMailboxName): ImapResult<ImapCopied>

    /**
     * Moves messages to another mailbox, with MOVE where the server offers it.
     *
     * @param set the messages.
     * @param target the target mailbox.
     * @return the moved messages, or why they could not be moved.
     * @since 1.0.0
     */
    public suspend fun move(set: ImapMessageSet, target: ImapMailboxName): ImapResult<ImapCopied>

    /**
     * Marks messages as deleted and expunges them, with UID EXPUNGE where the server offers it.
     *
     * @param set the messages.
     * @return success, or why the messages could not be deleted.
     * @since 1.0.0
     */
    public suspend fun delete(set: ImapMessageSet): ImapResult<Unit>

    /**
     * Removes every message that is marked as deleted.
     *
     * @return success, or why the messages could not be removed.
     * @since 1.0.0
     */
    public suspend fun expunge(): ImapResult<Unit>

    /**
     * Stores a message in the mailbox.
     *
     * @param content the bytes.
     * @param flags the flags.
     * @param receivedAt when the message was received, or null for now.
     * @return the appended message, or why it could not be stored.
     * @since 1.0.0
     */
    public suspend fun append(
        content: ByteString,
        flags: Set<ImapFlag> = emptySet(),
        receivedAt: Instant? = null,
    ): ImapResult<ImapAppended>
}
