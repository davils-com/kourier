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

package com.davils.kourier.imap.protocol

/**
 * A response code of RFC 5530 and RFC 9051, such as `UNAVAILABLE`.
 *
 * @property name the name of the code, such as `UNAVAILABLE`.
 * @property text the argument of the code, or null if it has none.
 * @since 1.0.0
 */
public class ImapResponseCode(public val name: String, public val text: String?) {
    /**
     * Whether the code tells a condition that may pass.
     *
     * @since 1.0.0
     */
    public val isTransient: Boolean get() = name in TRANSIENT

    private val identity: List<Any?> get() = listOf(name, text)

    override fun toString(): String = listOfNotNull(name, text).joinToString(separator = " ")

    override fun equals(other: Any?): Boolean = other is ImapResponseCode && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    /**
     * Creates values and holds the common ones.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The server is temporarily unavailable.
         *
         * @since 1.0.0
         */
        public const val UNAVAILABLE: String = "UNAVAILABLE"

        /**
         * The resource is in use.
         *
         * @since 1.0.0
         */
        public const val IN_USE: String = "INUSE"

        /**
         * A limit of the server was reached.
         *
         * @since 1.0.0
         */
        public const val LIMIT: String = "LIMIT"

        /**
         * The mailbox does not exist.
         *
         * @since 1.0.0
         */
        public const val NONEXISTENT: String = "NONEXISTENT"

        /**
         * The mailbox exists already.
         *
         * @since 1.0.0
         */
        public const val ALREADY_EXISTS: String = "ALREADYEXISTS"

        /**
         * The credentials were refused.
         *
         * @since 1.0.0
         */
        public const val AUTHENTICATION_FAILED: String = "AUTHENTICATIONFAILED"

        /**
         * The target mailbox does not exist but could be created.
         *
         * @since 1.0.0
         */
        public const val TRY_CREATE: String = "TRYCREATE"

        private val TRANSIENT: Set<String> = setOf(UNAVAILABLE, IN_USE, LIMIT)
    }
}
