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

import com.davils.konfetti.core.Event
import com.davils.kourier.smtp.outcome.SmtpFailureKind

/**
 * An event of an SMTP client, published on [com.davils.kourier.smtp.SmtpTopics.EVENTS] when an event bus is configured.
 * Events carry no mail content and no secrets.
 *
 * @since 1.0.0
 */
public sealed interface SmtpEvent : Event {
    /**
     * The host and port of the server, such as `mail.example.com:587`.
     *
     * @since 1.0.0
     */
    public val server: String

    /**
     * A session with the server was opened, secured and authenticated.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @since 1.0.0
     */
    public class SessionOpened(override val server: String) : SmtpEvent {
        override fun equals(other: Any?): Boolean = other is SessionOpened && server == other.server

        override fun hashCode(): Int = server.hashCode()

        override fun toString(): String = "SessionOpened(server=$server)"
    }

    /**
     * A session with the server could not be opened.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class SessionFailed(override val server: String, public val failure: SmtpFailureKind) :
        SmtpEvent {
        private val identity: List<Any?> get() = listOf(server, failure)

        override fun equals(other: Any?): Boolean = other is SessionFailed && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "SessionFailed(server=$server, failure=$failure)"
    }

    /**
     * A session with the server was closed.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @since 1.0.0
     */
    public class SessionClosed(override val server: String) : SmtpEvent {
        override fun equals(other: Any?): Boolean = other is SessionClosed && server == other.server

        override fun hashCode(): Int = server.hashCode()

        override fun toString(): String = "SessionClosed(server=$server)"
    }

    /**
     * The server accepted a mail for at least one recipient.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property messageId the message id of the mail, without angle brackets.
     * @property recipients how many recipients the server accepted.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Delivered(
        override val server: String,
        /**
         * The message id of the mail, without angle brackets.
         *
         * @since 1.0.0
         */
        public val messageId: String,
        /**
         * How many recipients the server accepted.
         *
         * @since 1.0.0
         */
        public val recipients: Int,
        /**
         * How many attempts were made.
         *
         * @since 1.0.0
         */
        public val attempts: Int,
    ) : SmtpEvent {
        private val identity: List<Any?> get() = listOf(server, messageId, recipients, attempts)

        override fun equals(other: Any?): Boolean = other is Delivered && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String =
            "Delivered(server=$server, messageId=$messageId, recipients=$recipients, attempts=$attempts)"
    }

    /**
     * The server rejected a mail for good.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property messageId the message id of the mail, without angle brackets.
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class Rejected(
        override val server: String,
        /**
         * The message id of the mail, without angle brackets.
         *
         * @since 1.0.0
         */
        public val messageId: String,
        /**
         * The kind of the failure.
         *
         * @since 1.0.0
         */
        public val failure: SmtpFailureKind,
    ) : SmtpEvent {
        private val identity: List<Any?> get() = listOf(server, messageId, failure)

        override fun equals(other: Any?): Boolean = other is Rejected && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Rejected(server=$server, messageId=$messageId, failure=$failure)"
    }

    /**
     * A mail could not be delivered after every attempt, for a reason that may pass.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property messageId the message id of the mail, without angle brackets.
     * @property failure the kind of the failure.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Failed(
        override val server: String,
        /**
         * The message id of the mail, without angle brackets.
         *
         * @since 1.0.0
         */
        public val messageId: String,
        /**
         * The kind of the failure.
         *
         * @since 1.0.0
         */
        public val failure: SmtpFailureKind,
        /**
         * How many attempts were made.
         *
         * @since 1.0.0
         */
        public val attempts: Int,
    ) : SmtpEvent {
        private val identity: List<Any?> get() = listOf(server, messageId, failure, attempts)

        override fun equals(other: Any?): Boolean = other is Failed && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String =
            "Failed(server=$server, messageId=$messageId, failure=$failure, attempts=$attempts)"
    }

    /**
     * The resilience policy refused to send a mail, such as while the circuit breaker is open.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property messageId the message id of the mail, without angle brackets.
     * @since 1.0.0
     */
    public class Refused(override val server: String, public val messageId: String) : SmtpEvent {
        private val identity: List<Any?> get() = listOf(server, messageId)

        override fun equals(other: Any?): Boolean = other is Refused && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Refused(server=$server, messageId=$messageId)"
    }
}
