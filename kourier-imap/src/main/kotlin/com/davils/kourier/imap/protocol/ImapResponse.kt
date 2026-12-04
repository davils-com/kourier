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
 * A tagged or status response of an IMAP server.
 *
 * @property status the status.
 * @property code the response code, or null.
 * @property text the human readable text.
 * @since 1.0.0
 */
public class ImapResponse(
    /**
     * The status.
     *
     * @since 1.0.0
     */
    public val status: ImapStatus,
    /**
     * The response code, or null.
     *
     * @since 1.0.0
     */
    public val code: ImapResponseCode?,
    /**
     * The human readable text.
     *
     * @since 1.0.0
     */
    public val text: String,
) {
    /**
     * Whether the status is OK.
     *
     * @since 1.0.0
     */
    public val isSuccess: Boolean get() = status == ImapStatus.Ok

    /**
     * Whether trying again later may succeed.
     *
     * @since 1.0.0
     */
    public val isTransient: Boolean get() = code?.isTransient == true

    private val identity: List<Any?> get() = listOf(status, code, text)

    override fun toString(): String = listOfNotNull(status.name.uppercase(), code?.let { found -> "[$found]" }, text)
        .joinToString(separator = " ")

    override fun equals(other: Any?): Boolean = other is ImapResponse && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()
}
