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

package com.davils.kourier.imap.mailbox

/**
 * The name of a mailbox, as the user sees it; Kourier encodes it in modified UTF-7 for the server.
 *
 * @property value the name.
 * @since 1.0.0
 */
@JvmInline
public value class ImapMailboxName(public val value: String) {
    /**
     * Whether the value is valid: not blank and free of line breaks and NUL characters.
     *
     * @since 1.0.0
     */
    public val isValid: Boolean get() = value.isNotEmpty() && value.none { character -> character.code < SPACE }

    override fun toString(): String = value

    /**
     * Creates values and holds the common ones.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val SPACE: Int = 0x20

        /**
         * The inbox, which every account has.
         *
         * @since 1.0.0
         */
        public val INBOX: ImapMailboxName = ImapMailboxName("INBOX")
    }
}
