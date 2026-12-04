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

package com.davils.kourier.imap.message

/**
 * A flag of a message, a system flag such as `\\Seen` or a keyword.
 *
 * @property value the flag, such as `\\Seen`, or a keyword.
 * @since 1.0.0
 */
@JvmInline
public value class ImapFlag(public val value: String) {
    /**
     * Whether the value is valid: not blank and free of line breaks and NUL characters.
     *
     * @since 1.0.0
     */
    public val isValid: Boolean get() = syntax.matches(value)

    override fun toString(): String = value

    /**
     * Creates values and holds the common ones.
     *
     * @since 1.0.0
     */
    public companion object {
        private val syntax: Regex = Regex("""\\?[!#$&'+\-./0-9:-Z^-z|~]+""")

        /**
         * The message was read.
         *
         * @since 1.0.0
         */
        public val SEEN: ImapFlag = ImapFlag("\\Seen")

        /**
         * The message was answered.
         *
         * @since 1.0.0
         */
        public val ANSWERED: ImapFlag = ImapFlag("\\Answered")

        /**
         * The message is flagged for attention.
         *
         * @since 1.0.0
         */
        public val FLAGGED: ImapFlag = ImapFlag("\\Flagged")

        /**
         * The message is marked for removal.
         *
         * @since 1.0.0
         */
        public val DELETED: ImapFlag = ImapFlag("\\Deleted")

        /**
         * The message is a draft.
         *
         * @since 1.0.0
         */
        public val DRAFT: ImapFlag = ImapFlag("\\Draft")
    }
}
