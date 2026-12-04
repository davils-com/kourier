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

import com.davils.kontinuity.core.CallRejectedException
import com.davils.kourier.imap.internal.orNone

/**
 * The result of an IMAP operation; failures are results, never exceptions.
 *
 * @param T the type of the value.
 * @since 1.0.0
 */
public sealed interface ImapResult<out T> {
    /**
     * The value of a success, or null.
     *
     * @since 1.0.0
     */
    public val valueOrNull: T? get() = (this as? Success<T>)?.value

    /**
     * The operation succeeded.
     *
     * @param T the type of the value.
     * @property value what the operation returned.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Success<out T>(public val value: T, public val attempts: Int) : ImapResult<T> {
        private val identity: List<Any?> get() = listOf(value, attempts)

        override fun equals(other: Any?): Boolean = other is Success<*> && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Success(value=${value.orNone()}, attempts=$attempts)"
    }

    /**
     * The server rejected the operation for good; it was not retried.
     *
     * @property failure the kind of the failure.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Rejected(public val failure: ImapFailure, public val attempts: Int) :
        ImapResult<Nothing> {
        private val identity: List<Any?> get() = listOf(failure, attempts)

        override fun equals(other: Any?): Boolean = other is Rejected && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Rejected(failure=$failure, attempts=$attempts)"
    }

    /**
     * The operation failed after every attempt, for a reason that may pass.
     *
     * @property failure the kind of the failure.
     * @property attempts how many attempts were made.
     * @since 1.0.0
     */
    public class Failed(public val failure: ImapFailure, public val attempts: Int) :
        ImapResult<Nothing> {
        private val identity: List<Any?> get() = listOf(failure, attempts)

        override fun equals(other: Any?): Boolean = other is Failed && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Failed(failure=$failure, attempts=$attempts)"
    }

    /**
     * The resilience policy refused to run the operation.
     *
     * @property rejection why the policy refused.
     * @since 1.0.0
     */
    public class Refused(public val rejection: CallRejectedException) : ImapResult<Nothing> {
        override fun equals(other: Any?): Boolean = other is Refused && rejection == other.rejection

        override fun hashCode(): Int = rejection.hashCode()

        override fun toString(): String = "Refused(rejection=$rejection)"
    }

    /**
     * The client was draining or closed.
     *
     * @since 1.0.0
     */
    public object Closed : ImapResult<Nothing> {
        override fun toString(): String = "Closed"
    }
}
