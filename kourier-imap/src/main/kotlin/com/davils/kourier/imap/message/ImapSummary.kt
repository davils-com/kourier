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

import kotlin.time.Instant

/**
 * A message without its content: its flags, size, envelope and structure.
 *
 * @property ref the reference of the message, or null if the server does not report it.
 * @property flags the flags.
 * @property size the size in bytes.
 * @property internalDate when the server received the message.
 * @property envelope the envelope.
 * @property structure the MIME structure.
 * @since 1.0.0
 */
public class ImapSummary(
    /**
     * The reference of the message, or null if the server does not report it.
     *
     * @since 1.0.0
     */
    public val ref: ImapMessageRef,
    /**
     * The flags.
     *
     * @since 1.0.0
     */
    public val flags: Set<ImapFlag>,
    /**
     * The size in bytes.
     *
     * @since 1.0.0
     */
    public val size: Long,
    /**
     * When the server received the message.
     *
     * @since 1.0.0
     */
    public val internalDate: Instant,
    /**
     * The envelope.
     *
     * @since 1.0.0
     */
    public val envelope: ImapEnvelope,
    /**
     * The MIME structure.
     *
     * @since 1.0.0
     */
    public val structure: ImapBodyStructure,
) {
    private val identity: List<Any?> get() = listOf(ref, flags, size, internalDate, envelope, structure)

    override fun equals(other: Any?): Boolean = other is ImapSummary && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String =
        "ImapSummary(ref=$ref, flags=$flags, size=$size, internalDate=$internalDate, envelope=$envelope, structure=$structure)"
}
