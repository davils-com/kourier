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

import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.internal.orNone
import kotlinx.io.bytestring.ByteString

/**
 * One decoded part of a message.
 *
 * @property section the section of the part, such as `1.2`, for reading it with
 * [com.davils.kourier.imap.ImapMailboxReader.part].
 * @property type the media type.
 * @property filename the file name, or null.
 * @property content the bytes.
 * @since 1.0.0
 */
public class ImapPart(
    /**
     * The section of the part, such as `1.2`, for reading it with [com.davils.kourier.imap.ImapMailboxReader.part].
     *
     * @since 1.0.0
     */
    public val section: String,
    /**
     * The media type.
     *
     * @since 1.0.0
     */
    public val type: ContentType,
    /**
     * The file name, or null.
     *
     * @since 1.0.0
     */
    public val filename: String?,
    /**
     * The bytes.
     *
     * @since 1.0.0
     */
    public val content: ByteString,
) {
    private val identity: List<Any?> get() = listOf(section, type, filename, content)

    override fun equals(other: Any?): Boolean = other is ImapPart && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String =
        "ImapPart(section=$section, type=$type, filename=${filename.orNone()}, content=$content)"
}
