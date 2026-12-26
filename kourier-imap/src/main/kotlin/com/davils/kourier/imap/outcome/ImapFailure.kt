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

import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.protocol.ImapResponse

/**
 * Why an IMAP operation failed. A failure is transient if trying again later may succeed.
 *
 * @since 1.0.0
 */
public sealed interface ImapFailure {
    /**
     * The kind of the failure, for metrics and events.
     *
     * @since 1.0.0
     */
    public val kind: ImapFailureKind

    /**
     * Whether trying again later may succeed.
     *
     * @since 1.0.0
     */
    public val isTransient: Boolean

    /**
     * The server could not be reached.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class ConnectionFailed(public val reason: String) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.ConnectionFailed
        override val isTransient: Boolean get() = true

        override fun equals(other: Any?): Boolean = other is ConnectionFailed && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "ConnectionFailed(reason=$reason)"
    }

    /**
     * The connection broke during the operation.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class ConnectionLost(public val reason: String) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.ConnectionLost
        override val isTransient: Boolean get() = true

        override fun equals(other: Any?): Boolean = other is ConnectionLost && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "ConnectionLost(reason=$reason)"
    }

    /**
     * The server did not answer in time, or the attempt took too long.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class TimedOut(public val reason: String) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.TimedOut
        override val isTransient: Boolean get() = true

        override fun equals(other: Any?): Boolean = other is TimedOut && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "TimedOut(reason=$reason)"
    }

    /**
     * The server refused to serve the session.
     *
     * @property response the response of the server.
     * @since 1.0.0
     */
    public class ServiceUnavailable(public val response: ImapResponse) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.ServiceUnavailable
        override val isTransient: Boolean get() = true

        override fun equals(other: Any?): Boolean = other is ServiceUnavailable && response == other.response

        override fun hashCode(): Int = response.hashCode()

        override fun toString(): String = "ServiceUnavailable(response=$response)"
    }

    /**
     * The server does not offer STARTTLS, but the client requires it.
     *
     * @since 1.0.0
     */
    public object TlsUnavailable : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.TlsUnavailable
        override val isTransient: Boolean get() = false

        override fun toString(): String = "TlsUnavailable"
    }

    /**
     * The TLS handshake failed.
     *
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class TlsFailed(public val failure: TlsFailure) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.TlsFailed
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is TlsFailed && failure == other.failure

        override fun hashCode(): Int = failure.hashCode()

        override fun toString(): String = "TlsFailed(failure=$failure)"
    }

    /**
     * The server offers no authentication the client can use, or there were no credentials to use:
     * the provider of the credentials failed, took too long or handed out credentials that cannot be used.
     *
     * A failure of the provider is transient, so it is retried; it says nothing about the server, so the circuit
     * breaker ignores it. The reason never shows what the provider threw.
     *
     * @property reason what went wrong, in constant text.
     * @property isTransient whether trying again later may succeed.
     * @since 1.0.0
     */
    public class AuthenticationUnavailable(
        /**
         * What went wrong, in constant text.
         *
         * @since 1.0.0
         */
        public val reason: String,
        override val isTransient: Boolean,
    ) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.AuthenticationUnavailable

        private val identity: List<Any?> get() = listOf(reason, isTransient)

        /**
         * Creates a failure that lasts, such as a server without a mechanism the client can use.
         *
         * @param reason what went wrong, in constant text.
         * @since 1.0.0
         */
        public constructor(reason: String) : this(reason, isTransient = false)

        override fun equals(other: Any?): Boolean = other is AuthenticationUnavailable && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "AuthenticationUnavailable(reason=$reason)"
    }

    /**
     * The server refused the credentials.
     *
     * @property response the response of the server.
     * @since 1.0.0
     */
    public class AuthenticationFailed(public val response: ImapResponse) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.AuthenticationFailed
        override val isTransient: Boolean get() = response.isTransient

        override fun equals(other: Any?): Boolean = other is AuthenticationFailed && response == other.response

        override fun hashCode(): Int = response.hashCode()

        override fun toString(): String = "AuthenticationFailed(response=$response)"
    }

    /**
     * The server rejected the command.
     *
     * @property response the response of the server.
     * @since 1.0.0
     */
    public class CommandRejected(public val response: ImapResponse) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.CommandRejected
        override val isTransient: Boolean get() = response.isTransient

        override fun equals(other: Any?): Boolean = other is CommandRejected && response == other.response

        override fun hashCode(): Int = response.hashCode()

        override fun toString(): String = "CommandRejected(response=$response)"
    }

    /**
     * The mailbox does not exist.
     *
     * @property mailbox the mailbox.
     * @since 1.0.0
     */
    public class MailboxNotFound(public val mailbox: ImapMailboxName) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.MailboxNotFound
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is MailboxNotFound && mailbox == other.mailbox

        override fun hashCode(): Int = mailbox.hashCode()

        override fun toString(): String = "MailboxNotFound(mailbox=$mailbox)"
    }

    /**
     * The mailbox exists already.
     *
     * @property mailbox the mailbox.
     * @since 1.0.0
     */
    public class MailboxExists(public val mailbox: ImapMailboxName) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.MailboxExists
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is MailboxExists && mailbox == other.mailbox

        override fun hashCode(): Int = mailbox.hashCode()

        override fun toString(): String = "MailboxExists(mailbox=$mailbox)"
    }

    /**
     * The UID validity of the mailbox changed, so the given UIDs are void.
     *
     * @property expected the UID validity the operation was given.
     * @property actual the UID validity of the mailbox.
     * @since 1.0.0
     */
    public class UidValidityChanged(
        /**
         * The UID validity the operation was given.
         *
         * @since 1.0.0
         */
        public val expected: ImapUidValidity,
        /**
         * The UID validity of the mailbox.
         *
         * @since 1.0.0
         */
        public val actual: ImapUidValidity,
    ) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.UidValidityChanged
        override val isTransient: Boolean get() = false

        private val identity: List<Any?> get() = listOf(expected, actual)

        override fun equals(other: Any?): Boolean = other is UidValidityChanged && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "UidValidityChanged(expected=$expected, actual=$actual)"
    }

    /**
     * The operation needs an extension the server does not offer.
     *
     * @property extension the name of the extension.
     * @since 1.0.0
     */
    public class ExtensionUnavailable(public val extension: String) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.ExtensionUnavailable
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is ExtensionUnavailable && extension == other.extension

        override fun hashCode(): Int = extension.hashCode()

        override fun toString(): String = "ExtensionUnavailable(extension=$extension)"
    }

    /**
     * Every watch is in use.
     *
     * @property limit the largest size the server accepts, in bytes.
     * @since 1.0.0
     */
    public class TooManyWatches(public val limit: Int) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.TooManyWatches
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is TooManyWatches && limit == other.limit

        override fun hashCode(): Int = limit.hashCode()

        override fun toString(): String = "TooManyWatches(limit=$limit)"
    }

    /**
     * The server sent more than the limits of the client allow.
     *
     * @property size the size in bytes.
     * @property limit the largest size the server accepts, in bytes.
     * @since 1.0.0
     */
    public class MessageTooLarge(public val size: Long, public val limit: Long) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.MessageTooLarge
        override val isTransient: Boolean get() = false

        private val identity: List<Any?> get() = listOf(size, limit)

        override fun equals(other: Any?): Boolean = other is MessageTooLarge && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "MessageTooLarge(size=$size, limit=$limit)"
    }

    /**
     * The server broke the IMAP protocol.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class ProtocolViolation(public val reason: String) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.ProtocolViolation
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is ProtocolViolation && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "ProtocolViolation(reason=$reason)"
    }

    /**
     * The connection broke while a change was in flight, so it is unknown whether it was made; it is never repeated.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class Ambiguous(public val reason: String) : ImapFailure {
        override val kind: ImapFailureKind get() = ImapFailureKind.Ambiguous
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is Ambiguous && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "Ambiguous(reason=$reason)"
    }
}
