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

import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.lifecycle.MailClient
import com.davils.kourier.imap.mailbox.ImapMailboxInfo
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult

/**
 * Reads and manages the mailboxes of one IMAP server through a pool of sessions, with retries, a circuit breaker and
 * a time limit.
 *
 * Create one with [imapClient]. A client is safe to use from many coroutines at once; nothing in it blocks a thread.
 * Every operation returns an [ImapResult] and never throws for a failure of the server. Close the client when it is no
 * longer needed, or let the coordinated shutdown of Knot do it with [com.davils.kourier.core.shutdown.mailClient].
 *
 * @since 1.0.0
 */
public interface ImapClient : MailClient {
    /**
     * Proves that the server can be used now: opens a new session, secures and authenticates it and has it answer a
     * NOOP, without touching a mailbox. Call it at startup to fail fast, or to check rotated credentials.
     *
     * It is one attempt that neither runs through the resilience policy nor counts for its circuit breaker, so it
     * tells the truth while the breaker is open. Every step has its timeout, and the whole call has the timeout of an
     * attempt. It waits for a free session of the pool and never opens more than the pool allows: only when the pool
     * is full does the new session take the place of one that is idle. The session stays in the pool if no other one
     * waits there. It never throws for a failure of the server.
     *
     * An implementation that does not override it, such as a fake of an application, always fails.
     *
     * @return success, or why the server cannot be used; a client that drains or is closed answers
     *   [ImapFailure.ConnectionFailed].
     * @since 2.1.0
     */
    public suspend fun connect(): Outcome<Unit, ImapFailure> =
        Outcome.Failure(ImapFailure.ConnectionFailed("the client cannot prove its connection"))

    /**
     * Lists the mailboxes of the account.
     *
     * @return the mailboxes, or why they could not be listed.
     * @since 1.0.0
     */
    public suspend fun mailboxes(): ImapResult<List<ImapMailboxInfo>>

    /**
     * Creates [mailbox].
     *
     * @param mailbox the name of the new mailbox.
     * @return success, or why the mailbox could not be created.
     * @since 1.0.0
     */
    public suspend fun create(mailbox: ImapMailboxName): ImapResult<Unit>

    /**
     * Deletes [mailbox] with every message in it.
     *
     * @param mailbox the mailbox.
     * @return success, or why the mailbox could not be deleted.
     * @since 1.0.0
     */
    public suspend fun delete(mailbox: ImapMailboxName): ImapResult<Unit>

    /**
     * Renames the mailbox [from] to [to].
     *
     * @param from the current name.
     * @param to the new name.
     * @return success, or why the mailbox could not be renamed.
     * @since 1.0.0
     */
    public suspend fun rename(from: ImapMailboxName, to: ImapMailboxName): ImapResult<Unit>

    /**
     * Returns a handle of the mailbox [name]; it does not contact the server.
     *
     * @param name the mailbox.
     * @return the handle, which reads, writes and watches the mailbox.
     * @since 1.0.0
     */
    public fun mailbox(name: ImapMailboxName): ImapMailbox
}
