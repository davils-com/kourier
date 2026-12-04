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

import com.davils.kourier.imap.internal.orNone

/**
 * A mailbox as the LIST command of the server describes it.
 *
 * @property name the name of the mailbox.
 * @property delimiter the hierarchy delimiter of the server, or null if it has none.
 * @property specialUse the special use of RFC 6154, such as sent or trash, or null.
 * @property isSelectable whether the mailbox can hold messages.
 * @property hasChildren whether the mailbox has children, or null if the server did not say.
 * @since 1.0.0
 */
public class ImapMailboxInfo(
    /**
     * The name of the mailbox.
     *
     * @since 1.0.0
     */
    public val name: ImapMailboxName,
    /**
     * The hierarchy delimiter of the server, or null if it has none.
     *
     * @since 1.0.0
     */
    public val delimiter: Char?,
    /**
     * The special use of RFC 6154, such as sent or trash, or null.
     *
     * @since 1.0.0
     */
    public val specialUse: ImapSpecialUse?,
    /**
     * Whether the mailbox can hold messages.
     *
     * @since 1.0.0
     */
    public val isSelectable: Boolean,
    /**
     * Whether the mailbox has children, or null if the server did not say.
     *
     * @since 1.0.0
     */
    public val hasChildren: Boolean?,
) {
    private val identity: List<Any?> get() = listOf(name, delimiter, specialUse, isSelectable, hasChildren)

    override fun equals(other: Any?): Boolean = other is ImapMailboxInfo && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String =
        "ImapMailboxInfo(name=$name, delimiter=${delimiter.orNone()}, specialUse=${specialUse.orNone()}, isSelectable=$isSelectable, hasChildren=${hasChildren.orNone()})"
}
