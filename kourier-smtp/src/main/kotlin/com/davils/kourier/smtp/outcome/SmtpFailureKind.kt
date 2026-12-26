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

package com.davils.kourier.smtp.outcome

/**
 * The kinds of [SmtpFailure], for metrics and events.
 *
 * @since 1.0.0
 */
public enum class SmtpFailureKind {
    /**
     * The server could not be reached.
     *
     * @since 1.0.0
     */
    ConnectionFailed,

    /**
     * The connection broke during the conversation.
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
     * The server offers no authentication mechanism the client can use, or the credentials could not be fetched.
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
     * The server refused the sender.
     *
     * @since 1.0.0
     */
    SenderRejected,

    /**
     * The server refused every recipient.
     *
     * @since 1.0.0
     */
    RecipientsRejected,

    /**
     * The server refused the content of the mail.
     *
     * @since 1.0.0
     */
    MessageRejected,

    /**
     * The mail is larger than the server accepts.
     *
     * @since 1.0.0
     */
    MessageTooLarge,

    /**
     * The mail needs SMTPUTF8, which the server does not offer.
     *
     * @since 1.0.0
     */
    InternationalUnsupported,

    /**
     * The server broke the SMTP protocol.
     *
     * @since 1.0.0
     */
    ProtocolViolation,

    /**
     * The connection broke after the content was sent, so it is unknown whether the mail was delivered; it is never
     * sent again.
     *
     * @since 1.0.0
     */
    Ambiguous,
}
