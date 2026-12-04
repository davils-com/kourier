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

package com.davils.kourier.imap.message

/**
 * A set of messages of one mailbox with one UID validity.
 *
 * @property uidValidity the UID validity of the mailbox; UIDs are only valid together with it.
 * @property uids the UIDs.
 * @since 1.0.0
 */
public class ImapMessageSet(public val uidValidity: ImapUidValidity, public val uids: List<ImapUid>) {
    /**
     * Whether the set holds no message.
     *
     * @since 1.0.0
     */
    public val isEmpty: Boolean get() = uids.isEmpty()

    /**
     * The references of the messages.
     *
     * @since 1.0.0
     */
    public val refs: List<ImapMessageRef> get() = uids.map { uid -> ImapMessageRef(uidValidity, uid) }

    private val identity: List<Any?> get() = listOf(uidValidity, uids)

    override fun equals(other: Any?): Boolean = other is ImapMessageSet && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String = "ImapMessageSet(uidValidity=$uidValidity, uids=$uids)"

    /**
     * Creates values and holds the common ones.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * Returns the set of [refs], which must share their UID validity.
         *
         * @param ref the reference of the message.
         * @return the set.
         * @since 1.0.0
         */
        public fun of(ref: ImapMessageRef): ImapMessageSet = ImapMessageSet(
            ref.uidValidity,
            listOf(ref.uid),
        )
    }
}
