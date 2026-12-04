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

/**
 * The operations of an IMAP client, for metrics, events and traces.
 *
 * @property isIdempotent whether the operation changes nothing, so running it twice is harmless.
 * @since 1.0.0
 */
public enum class ImapOperation(public val isIdempotent: Boolean) {
    /**
     * Listing the mailboxes.
     *
     * @since 1.0.0
     */
    Mailboxes(isIdempotent = true),

    /**
     * Creating a mailbox.
     *
     * @since 1.0.0
     */
    Create(isIdempotent = false),

    /**
     * Deleting a mailbox.
     *
     * @since 1.0.0
     */
    Delete(isIdempotent = false),

    /**
     * Renaming a mailbox.
     *
     * @since 1.0.0
     */
    Rename(isIdempotent = false),

    /**
     * Reading the status of a mailbox.
     *
     * @since 1.0.0
     */
    Status(isIdempotent = true),

    /**
     * Searching a mailbox.
     *
     * @since 1.0.0
     */
    Search(isIdempotent = true),

    /**
     * Reading the summaries of messages.
     *
     * @since 1.0.0
     */
    Summaries(isIdempotent = true),

    /**
     * Reading and parsing a message.
     *
     * @since 1.0.0
     */
    Message(isIdempotent = true),

    /**
     * Reading a raw message.
     *
     * @since 1.0.0
     */
    Raw(isIdempotent = true),

    /**
     * Reading a part of a message.
     *
     * @since 1.0.0
     */
    Part(isIdempotent = true),

    /**
     * Adding flags to messages.
     *
     * @since 1.0.0
     */
    AddFlags(isIdempotent = true),

    /**
     * Removing flags from messages.
     *
     * @since 1.0.0
     */
    RemoveFlags(isIdempotent = true),

    /**
     * Copying messages.
     *
     * @since 1.0.0
     */
    Copy(isIdempotent = false),

    /**
     * Moving messages.
     *
     * @since 1.0.0
     */
    Move(isIdempotent = false),

    /**
     * Deleting messages.
     *
     * @since 1.0.0
     */
    DeleteMessages(isIdempotent = false),

    /**
     * Expunging deleted messages.
     *
     * @since 1.0.0
     */
    Expunge(isIdempotent = false),

    /**
     * Appending a message.
     *
     * @since 1.0.0
     */
    Append(isIdempotent = false),
}
