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

package com.davils.kourier.imap.watch

import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.outcome.ImapFailure

/**
 * A change of a watched mailbox.
 *
 * @since 1.0.0
 */
public sealed interface ImapChange {
    /**
     * New messages arrived.
     *
     * @property messages how many messages the mailbox holds.
     * @since 1.0.0
     */
    public class Arrived(public val messages: ImapMessageSet) : ImapChange {
        override fun equals(other: Any?): Boolean = other is Arrived && messages == other.messages

        override fun hashCode(): Int = messages.hashCode()

        override fun toString(): String = "Arrived(messages=$messages)"
    }

    /**
     * Messages were removed.
     *
     * @property messages how many messages the mailbox holds.
     * @since 1.0.0
     */
    public class Expunged(public val messages: ImapMessageSet) : ImapChange {
        override fun equals(other: Any?): Boolean = other is Expunged && messages == other.messages

        override fun hashCode(): Int = messages.hashCode()

        override fun toString(): String = "Expunged(messages=$messages)"
    }

    /**
     * The flags of a message changed.
     *
     * @property ref the reference of the message, or null if the server does not report it.
     * @property flags the flags.
     * @since 1.0.0
     */
    public class FlagsChanged(public val ref: ImapMessageRef, public val flags: Set<ImapFlag>) :
        ImapChange {
        private val identity: List<Any?> get() = listOf(ref, flags)

        override fun equals(other: Any?): Boolean = other is FlagsChanged && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "FlagsChanged(ref=$ref, flags=$flags)"
    }

    /**
     * The UID validity changed; every reference to the mailbox is void.
     *
     * @property uidValidity the UID validity of the mailbox; UIDs are only valid together with it.
     * @since 1.0.0
     */
    public class Invalidated(public val uidValidity: ImapUidValidity) : ImapChange {
        override fun equals(other: Any?): Boolean = other is Invalidated && uidValidity == other.uidValidity

        override fun hashCode(): Int = uidValidity.hashCode()

        override fun toString(): String = "Invalidated(uidValidity=$uidValidity)"
    }

    /**
     * The watch lost its connection and starts again.
     *
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class Interrupted(public val failure: ImapFailure) : ImapChange {
        override fun equals(other: Any?): Boolean = other is Interrupted && failure == other.failure

        override fun hashCode(): Int = failure.hashCode()

        override fun toString(): String = "Interrupted(failure=$failure)"
    }

    /**
     * The watch ended for good.
     *
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class Stopped(public val failure: ImapFailure) : ImapChange {
        override fun equals(other: Any?): Boolean = other is Stopped && failure == other.failure

        override fun hashCode(): Int = failure.hashCode()

        override fun toString(): String = "Stopped(failure=$failure)"
    }
}
