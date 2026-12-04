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

package com.davils.kourier.imap.mime

/**
 * The headers of a parsed message, in their order.
 *
 * @param entries the headers.
 * @since 1.0.0
 */
public class ImapHeaders(entries: List<ImapHeader>) {
    /**
     * The headers.
     *
     * @since 1.0.0
     */
    public val entries: List<ImapHeader> = entries.toList()

    /**
     * Returns the first value of the header [name], compared without case.
     *
     * @param name the name of the header.
     * @return the value, or null if the message has no such header.
     * @since 1.0.0
     */
    public operator fun get(name: String): String? = all(name).firstOrNull()

    /**
     * Returns every value of the header [name], compared without case.
     *
     * @param name the name of the header, compared without case.
     * @return the values, in their order.
     * @since 1.0.0
     */
    public fun all(name: String): List<String> {
        val matching = entries.filter { header -> header.name.equals(name, ignoreCase = true) }
        return matching.map(ImapHeader::value)
    }

    override fun equals(other: Any?): Boolean = other is ImapHeaders && other.entries == entries

    override fun hashCode(): Int = entries.hashCode()

    override fun toString(): String = "ImapHeaders($entries)"

    /**
     * Creates values and holds the common ones.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * No headers.
         *
         * @since 1.0.0
         */
        public val EMPTY: ImapHeaders = ImapHeaders(emptyList())
    }
}
