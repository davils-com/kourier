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

import com.davils.konfetti.core.Event
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailureKind

/**
 * An event of an IMAP client, published on [com.davils.kourier.imap.ImapTopics.EVENTS] when an event bus is configured.
 * Events carry no mail content and no secrets.
 *
 * @since 1.0.0
 */
public sealed interface ImapEvent : Event {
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
    public class SessionOpened(override val server: String) : ImapEvent {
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
    public class SessionFailed(override val server: String, public val failure: ImapFailureKind) :
        ImapEvent {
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
    public class SessionClosed(override val server: String) : ImapEvent {
        override fun equals(other: Any?): Boolean = other is SessionClosed && server == other.server

        override fun hashCode(): Int = server.hashCode()

        override fun toString(): String = "SessionClosed(server=$server)"
    }

    /**
     * The server rejected an operation for good.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property operation the operation.
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class Rejected(
        override val server: String,
        /**
         * The operation.
         *
         * @since 1.0.0
         */
        public val operation: ImapOperation,
        /**
         * The kind of the failure.
         *
         * @since 1.0.0
         */
        public val failure: ImapFailureKind,
    ) : ImapEvent {
        private val identity: List<Any?> get() = listOf(server, operation, failure)

        override fun equals(other: Any?): Boolean = other is Rejected && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Rejected(server=$server, operation=$operation, failure=$failure)"
    }

    /**
     * An operation failed after every attempt, for a reason that may pass.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property operation the operation.
     * @property failure the kind of the failure.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Failed(
        override val server: String,
        /**
         * The operation.
         *
         * @since 1.0.0
         */
        public val operation: ImapOperation,
        /**
         * The kind of the failure.
         *
         * @since 1.0.0
         */
        public val failure: ImapFailureKind,
        /**
         * How many attempts were made.
         *
         * @since 1.0.0
         */
        public val attempts: Int,
    ) : ImapEvent {
        private val identity: List<Any?> get() = listOf(server, operation, failure, attempts)

        override fun equals(other: Any?): Boolean = other is Failed && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String =
            "Failed(server=$server, operation=$operation, failure=$failure, attempts=$attempts)"
    }

    /**
     * The resilience policy refused to run an operation.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property operation the operation.
     * @since 1.0.0
     */
    public class Refused(override val server: String, public val operation: ImapOperation) : ImapEvent {
        private val identity: List<Any?> get() = listOf(server, operation)

        override fun equals(other: Any?): Boolean = other is Refused && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Refused(server=$server, operation=$operation)"
    }

    /**
     * A mailbox is watched.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property mailbox the mailbox.
     * @since 1.0.0
     */
    public class WatchStarted(override val server: String, public val mailbox: ImapMailboxName) :
        ImapEvent {
        private val identity: List<Any?> get() = listOf(server, mailbox)

        override fun equals(other: Any?): Boolean = other is WatchStarted && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "WatchStarted(server=$server, mailbox=$mailbox)"
    }

    /**
     * A watch lost its connection and starts again.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property mailbox the mailbox.
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class WatchInterrupted(
        override val server: String,
        /**
         * The mailbox.
         *
         * @since 1.0.0
         */
        public val mailbox: ImapMailboxName,
        /**
         * The kind of the failure.
         *
         * @since 1.0.0
         */
        public val failure: ImapFailureKind,
    ) : ImapEvent {
        private val identity: List<Any?> get() = listOf(server, mailbox, failure)

        override fun equals(other: Any?): Boolean = other is WatchInterrupted && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "WatchInterrupted(server=$server, mailbox=$mailbox, failure=$failure)"
    }

    /**
     * A watch ended.
     *
     * @property server the host and port of the server, such as `mail.example.com:587`.
     * @property mailbox the mailbox.
     * @since 1.0.0
     */
    public class WatchStopped(override val server: String, public val mailbox: ImapMailboxName) :
        ImapEvent {
        private val identity: List<Any?> get() = listOf(server, mailbox)

        override fun equals(other: Any?): Boolean = other is WatchStopped && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "WatchStopped(server=$server, mailbox=$mailbox)"
    }
}
