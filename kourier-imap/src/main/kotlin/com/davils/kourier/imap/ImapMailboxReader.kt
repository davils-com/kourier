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

import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapPart
import com.davils.kourier.imap.message.ImapRawMessage
import com.davils.kourier.imap.message.ImapSummary
import com.davils.kourier.imap.mime.ImapMail
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.search.ImapSearchBuilder

/**
 * Reads the messages of a mailbox.
 *
 * @since 1.0.0
 */
public interface ImapMailboxReader {
    /**
     * Searches the mailbox.
     *
     * @param block describes it.
     * @return the matching messages, or why the search failed.
     * @since 1.0.0
     */
    public suspend fun search(block: ImapSearchBuilder.() -> Unit): ImapResult<ImapMessageSet>

    /**
     * Reads the flags, size, envelope and structure of messages, without their content.
     *
     * @param set the messages.
     * @return the summaries, or why they could not be read.
     * @since 1.0.0
     */
    public suspend fun summaries(set: ImapMessageSet): ImapResult<List<ImapSummary>>

    /**
     * Reads a whole message and parses its MIME structure, within the limits of the client.
     *
     * @param ref the reference of the message.
     * @return the parsed message, or null if it does not exist, or why it could not be read.
     * @since 1.0.0
     */
    public suspend fun message(ref: ImapMessageRef): ImapResult<ImapMail?>

    /**
     * Reads a whole message as it is stored, within the limits of the client.
     *
     * @param ref the reference of the message.
     * @return the raw message, or null if it does not exist, or why it could not be read.
     * @since 1.0.0
     */
    public suspend fun raw(ref: ImapMessageRef): ImapResult<ImapRawMessage?>

    /**
     * Reads one decoded part of a message.
     *
     * @param ref the reference of the message.
     * @param section the section of the part, such as `1.2`.
     * @return the part, or null if it does not exist, or why it could not be read.
     * @since 1.0.0
     */
    public suspend fun part(ref: ImapMessageRef, section: String): ImapResult<ImapPart?>
}
