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

package com.davils.kourier.imap.action

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.imap.internal.orNone
import com.davils.kourier.imap.outcome.ImapFailure

/**
 * The outcome of one run of an IMAP action on one session, before resilience and results.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @param T the type of the value.
 * @since 1.0.0
 */
@DavilsInternal
public sealed interface ActionOutcome<out T> {
    /**
     * The action succeeded.
     *
     * @param T the type of the value.
     * @property value what it returned.
     * @since 1.0.0
     */
    public class Done<out T>(public val value: T) : ActionOutcome<T> {
        override fun equals(other: Any?): Boolean = other is Done<*> && value == other.value

        override fun hashCode(): Int = value.hashCode()

        override fun toString(): String = "Done(value=${value.orNone()})"
    }

    /**
     * The action failed.
     *
     * @property failure why.
     * @since 1.0.0
     */
    public class Failed(public val failure: ImapFailure) : ActionOutcome<Nothing> {
        override fun equals(other: Any?): Boolean = other is Failed && failure == other.failure

        override fun hashCode(): Int = failure.hashCode()

        override fun toString(): String = "Failed(failure=$failure)"
    }
}
