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

import com.davils.kontinuity.core.CallRejectedException
import com.davils.kourier.core.address.MailAddress

/**
 * The result of sending a mail; failures are results, never exceptions.
 *
 * @since 1.0.0
 */
public sealed interface SmtpSendResult {
    /**
     * The server accepted the mail for at least one recipient.
     *
     * @property messageId the message id of the mail, without angle brackets.
     * @property accepted the recipients the server accepted.
     * @property rejected the recipients the server refused.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Delivered(
        /**
         * The message id of the mail, without angle brackets.
         *
         * @since 1.0.0
         */
        public val messageId: String,
        /**
         * The recipients the server accepted.
         *
         * @since 1.0.0
         */
        public val accepted: List<MailAddress>,
        /**
         * The recipients the server refused.
         *
         * @since 1.0.0
         */
        public val rejected: List<SmtpRecipientRejection>,
        /**
         * How many attempts were made.
         *
         * @since 1.0.0
         */
        public val attempts: Int,
    ) : SmtpSendResult {
        private val identity: List<Any?> get() = listOf(messageId, accepted, rejected, attempts)

        override fun equals(other: Any?): Boolean = other is Delivered && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String =
            "Delivered(messageId=$messageId, accepted=$accepted, rejected=$rejected, attempts=$attempts)"
    }

    /**
     * The server rejected the mail for good; it was not retried.
     *
     * @property failure the kind of the failure.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Rejected(public val failure: SmtpFailure, public val attempts: Int) : SmtpSendResult {
        private val identity: List<Any?> get() = listOf(failure, attempts)

        override fun equals(other: Any?): Boolean = other is Rejected && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Rejected(failure=$failure, attempts=$attempts)"
    }

    /**
     * The mail could not be delivered after every attempt, for a reason that may pass.
     *
     * @property failure the kind of the failure.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Failed(public val failure: SmtpFailure, public val attempts: Int) : SmtpSendResult {
        private val identity: List<Any?> get() = listOf(failure, attempts)

        override fun equals(other: Any?): Boolean = other is Failed && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Failed(failure=$failure, attempts=$attempts)"
    }

    /**
     * The resilience policy refused to send the mail, such as while the circuit breaker is open.
     *
     * @property rejection why the policy refused.
     * @since 1.0.0
     */
    public class Refused(public val rejection: CallRejectedException) : SmtpSendResult {
        override fun equals(other: Any?): Boolean = other is Refused && rejection == other.rejection

        override fun hashCode(): Int = rejection.hashCode()

        override fun toString(): String = "Refused(rejection=$rejection)"
    }

    /**
     * The client was draining or closed.
     *
     * @since 1.0.0
     */
    public object Closed : SmtpSendResult {
        override fun toString(): String = "Closed"
    }
}
