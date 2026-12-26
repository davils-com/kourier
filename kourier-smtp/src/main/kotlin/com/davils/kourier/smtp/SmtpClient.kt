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

package com.davils.kourier.smtp

import com.davils.kore.core.outcome.Outcome
import com.davils.kourier.core.lifecycle.MailClient
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult

/**
 * Sends mail to one SMTP server through a pool of sessions, with retries, a circuit breaker and a time limit.
 *
 * Create one with [smtpClient]. A client is safe to use from many coroutines at once; at most
 * [com.davils.kourier.smtp.builder.SmtpPool.maxSessions] mails are sent at the same time and the others wait for a
 * session. Nothing in the client blocks a thread. Close the client when it is no longer needed, or let the coordinated
 * shutdown of Knot do it with [com.davils.kourier.core.shutdown.mailClient].
 *
 * @since 1.0.0
 */
public interface SmtpClient : MailClient {
    /**
     * Proves that the server can be used now: opens a new session, secures and authenticates it and has it answer a
     * NOOP, without sending a mail. Call it at startup to fail fast, or to check rotated credentials.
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
     *   [SmtpFailure.ConnectionFailed].
     * @since 2.1.0
     */
    public suspend fun connect(): Outcome<Unit, SmtpFailure> =
        Outcome.Failure(SmtpFailure.ConnectionFailed("the client cannot prove its connection"))

    /**
     * Sends [mail] and tells how it went; it never throws for a failure of the delivery.
     *
     * A transient failure is retried by the resilience policy of the client. A mail that the server accepted for
     * some recipients is [SmtpSendResult.Delivered], with the refused recipients listed.
     *
     * @param mail the mail; it was validated when it was built.
     * @return the result of the delivery.
     * @since 1.0.0
     */
    public suspend fun send(mail: Mail): SmtpSendResult
}
