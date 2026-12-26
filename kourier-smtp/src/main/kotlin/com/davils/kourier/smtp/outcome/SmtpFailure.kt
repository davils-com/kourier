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

import com.davils.kourier.core.security.TlsFailure
import com.davils.kourier.smtp.protocol.SmtpReply

/**
 * Why sending a mail failed. A failure is transient if trying again later may succeed.
 *
 * @since 1.0.0
 */
public sealed interface SmtpFailure {
    /**
     * The kind of the failure, for metrics and events.
     *
     * @since 1.0.0
     */
    public val kind: SmtpFailureKind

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
    public class ConnectionFailed(public val reason: String) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.ConnectionFailed
        override val isTransient: Boolean get() = true

        override fun equals(other: Any?): Boolean = other is ConnectionFailed && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "ConnectionFailed(reason=$reason)"
    }

    /**
     * The connection broke during the conversation.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class ConnectionLost(public val reason: String) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.ConnectionLost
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
    public class TimedOut(public val reason: String) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.TimedOut
        override val isTransient: Boolean get() = true

        override fun equals(other: Any?): Boolean = other is TimedOut && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "TimedOut(reason=$reason)"
    }

    /**
     * The server refused to serve the session.
     *
     * @property reply the reply of the server.
     * @since 1.0.0
     */
    public class ServiceUnavailable(public val reply: SmtpReply) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.ServiceUnavailable
        override val isTransient: Boolean get() = reply.isTransient

        override fun equals(other: Any?): Boolean = other is ServiceUnavailable && reply == other.reply

        override fun hashCode(): Int = reply.hashCode()

        override fun toString(): String = "ServiceUnavailable(reply=$reply)"
    }

    /**
     * The server does not offer STARTTLS, but the client requires it.
     *
     * @since 1.0.0
     */
    public object TlsUnavailable : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.TlsUnavailable
        override val isTransient: Boolean get() = false

        override fun toString(): String = "TlsUnavailable"
    }

    /**
     * The TLS handshake failed.
     *
     * @property failure the kind of the failure.
     * @since 1.0.0
     */
    public class TlsFailed(public val failure: TlsFailure) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.TlsFailed
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is TlsFailed && failure == other.failure

        override fun hashCode(): Int = failure.hashCode()

        override fun toString(): String = "TlsFailed(failure=$failure)"
    }

    /**
     * The server offers no authentication mechanism the client can use, or there were no credentials to use:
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
    ) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.AuthenticationUnavailable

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
     * @property reply the reply of the server.
     * @since 1.0.0
     */
    public class AuthenticationFailed(public val reply: SmtpReply) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.AuthenticationFailed
        override val isTransient: Boolean get() = reply.isTransient

        override fun equals(other: Any?): Boolean = other is AuthenticationFailed && reply == other.reply

        override fun hashCode(): Int = reply.hashCode()

        override fun toString(): String = "AuthenticationFailed(reply=$reply)"
    }

    /**
     * The server refused the sender.
     *
     * @property reply the reply of the server.
     * @since 1.0.0
     */
    public class SenderRejected(public val reply: SmtpReply) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.SenderRejected
        override val isTransient: Boolean get() = reply.isTransient

        override fun equals(other: Any?): Boolean = other is SenderRejected && reply == other.reply

        override fun hashCode(): Int = reply.hashCode()

        override fun toString(): String = "SenderRejected(reply=$reply)"
    }

    /**
     * The server refused every recipient.
     *
     * @property rejections the refused recipients and why.
     * @since 1.0.0
     */
    public class RecipientsRejected(public val rejections: List<SmtpRecipientRejection>) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.RecipientsRejected
        override val isTransient: Boolean get() = rejections.all { rejection -> rejection.reply.isTransient }

        override fun equals(other: Any?): Boolean = other is RecipientsRejected && rejections == other.rejections

        override fun hashCode(): Int = rejections.hashCode()

        override fun toString(): String = "RecipientsRejected(rejections=$rejections)"
    }

    /**
     * The server refused the content of the mail.
     *
     * @property reply the reply of the server.
     * @since 1.0.0
     */
    public class MessageRejected(public val reply: SmtpReply) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.MessageRejected
        override val isTransient: Boolean get() = reply.isTransient

        override fun equals(other: Any?): Boolean = other is MessageRejected && reply == other.reply

        override fun hashCode(): Int = reply.hashCode()

        override fun toString(): String = "MessageRejected(reply=$reply)"
    }

    /**
     * The mail is larger than the server accepts.
     *
     * @property size the size in bytes.
     * @property limit the largest size the server accepts, in bytes.
     * @since 1.0.0
     */
    public class MessageTooLarge(public val size: Long, public val limit: Long) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.MessageTooLarge
        override val isTransient: Boolean get() = false

        private val identity: List<Any?> get() = listOf(size, limit)

        override fun equals(other: Any?): Boolean = other is MessageTooLarge && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "MessageTooLarge(size=$size, limit=$limit)"
    }

    /**
     * The mail needs SMTPUTF8, which the server does not offer.
     *
     * @since 1.0.0
     */
    public object InternationalUnsupported : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.InternationalUnsupported
        override val isTransient: Boolean get() = false

        override fun toString(): String = "InternationalUnsupported"
    }

    /**
     * The server broke the SMTP protocol.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class ProtocolViolation(public val reason: String) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.ProtocolViolation
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is ProtocolViolation && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "ProtocolViolation(reason=$reason)"
    }

    /**
     * The connection broke after the content was sent, so it is unknown whether the mail was delivered; it is never
     * sent again.
     *
     * @property reason what went wrong, in constant text.
     * @since 1.0.0
     */
    public class Ambiguous(public val reason: String) : SmtpFailure {
        override val kind: SmtpFailureKind get() = SmtpFailureKind.Ambiguous
        override val isTransient: Boolean get() = false

        override fun equals(other: Any?): Boolean = other is Ambiguous && reason == other.reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "Ambiguous(reason=$reason)"
    }
}
