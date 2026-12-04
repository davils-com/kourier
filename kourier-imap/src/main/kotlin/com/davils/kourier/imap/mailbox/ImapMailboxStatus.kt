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

package com.davils.kourier.imap.mailbox

import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity

/**
 * The status of a mailbox.
 *
 * @property name the name of the mailbox.
 * @property messages how many messages the mailbox holds.
 * @property unseen how many messages are not seen.
 * @property uidNext the UID the next message will get.
 * @property uidValidity the UID validity of the mailbox; UIDs are only valid together with it.
 * @since 1.0.0
 */
public class ImapMailboxStatus(
    /**
     * The name of the mailbox.
     *
     * @since 1.0.0
     */
    public val name: ImapMailboxName,
    /**
     * How many messages the mailbox holds.
     *
     * @since 1.0.0
     */
    public val messages: Long,
    /**
     * How many messages are not seen.
     *
     * @since 1.0.0
     */
    public val unseen: Long,
    /**
     * The UID the next message will get.
     *
     * @since 1.0.0
     */
    public val uidNext: ImapUid,
    /**
     * The UID validity of the mailbox; UIDs are only valid together with it.
     *
     * @since 1.0.0
     */
    public val uidValidity: ImapUidValidity,
) {
    private val identity: List<Any?> get() = listOf(name, messages, unseen, uidNext, uidValidity)

    override fun equals(other: Any?): Boolean = other is ImapMailboxStatus && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String =
        "ImapMailboxStatus(name=$name, messages=$messages, unseen=$unseen, uidNext=$uidNext, uidValidity=$uidValidity)"
}
