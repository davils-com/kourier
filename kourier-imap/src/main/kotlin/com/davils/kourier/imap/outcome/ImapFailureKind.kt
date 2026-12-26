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

package com.davils.kourier.imap.outcome

/**
 * The kinds of [ImapFailure], for metrics and events.
 *
 * @since 1.0.0
 */
public enum class ImapFailureKind {
    /**
     * The server could not be reached.
     *
     * @since 1.0.0
     */
    ConnectionFailed,

    /**
     * The connection broke during the operation.
     *
     * @since 1.0.0
     */
    ConnectionLost,

    /**
     * The server did not answer in time, or the attempt took too long.
     *
     * @since 1.0.0
     */
    TimedOut,

    /**
     * The server refused to serve the session.
     *
     * @since 1.0.0
     */
    ServiceUnavailable,

    /**
     * The server does not offer STARTTLS, but the client requires it.
     *
     * @since 1.0.0
     */
    TlsUnavailable,

    /**
     * The TLS handshake failed.
     *
     * @since 1.0.0
     */
    TlsFailed,

    /**
     * The server offers no authentication the client can use, or the credentials could not be fetched.
     *
     * @since 1.0.0
     */
    AuthenticationUnavailable,

    /**
     * The server refused the credentials.
     *
     * @since 1.0.0
     */
    AuthenticationFailed,

    /**
     * The server rejected the command.
     *
     * @since 1.0.0
     */
    CommandRejected,

    /**
     * The mailbox does not exist.
     *
     * @since 1.0.0
     */
    MailboxNotFound,

    /**
     * The mailbox exists already.
     *
     * @since 1.0.0
     */
    MailboxExists,

    /**
     * The UID validity of the mailbox changed, so the given UIDs are void.
     *
     * @since 1.0.0
     */
    UidValidityChanged,

    /**
     * The operation needs an extension the server does not offer.
     *
     * @since 1.0.0
     */
    ExtensionUnavailable,

    /**
     * Every watch is in use.
     *
     * @since 1.0.0
     */
    TooManyWatches,

    /**
     * The server sent more than the limits of the client allow.
     *
     * @since 1.0.0
     */
    MessageTooLarge,

    /**
     * The server broke the IMAP protocol.
     *
     * @since 1.0.0
     */
    ProtocolViolation,

    /**
     * The connection broke while a change was in flight, so it is unknown whether it was made; it is never repeated.
     *
     * @since 1.0.0
     */
    Ambiguous,
}
