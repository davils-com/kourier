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
 * The content disposition of a part of RFC 2183.
 *
 * @property type the disposition, such as `attachment` or `inline`.
 * @property parameters the parameters of the content type.
 * @since 1.0.0
 */
public class ImapDisposition(public val type: String, public val parameters: Map<String, String>) {
    /**
     * Whether the part is an attachment.
     *
     * @since 1.0.0
     */
    public val isAttachment: Boolean get() = type.equals(ATTACHMENT, ignoreCase = true)

    /**
     * The file name, or null.
     *
     * @since 1.0.0
     */
    public val filename: String? get() = parameters[FILENAME]

    private val identity: List<Any?> get() = listOf(type, parameters)

    override fun equals(other: Any?): Boolean = other is ImapDisposition && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String = "ImapDisposition(type=$type, parameters=$parameters)"

    private companion object {
        private const val ATTACHMENT: String = "attachment"
        private const val FILENAME: String = "filename"
    }
}
