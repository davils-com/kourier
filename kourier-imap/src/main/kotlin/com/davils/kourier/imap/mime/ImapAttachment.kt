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

import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.internal.orNone
import kotlinx.io.bytestring.ByteString

/**
 * An attachment of a parsed message.
 *
 * @property filename the file name, or null.
 * @property type the media type.
 * @property content the bytes.
 * @property contentId the content id the HTML body refers to with `cid:`.
 * @since 1.0.0
 */
public class ImapAttachment(
    /**
     * The file name, or null.
     *
     * @since 1.0.0
     */
    public val filename: String?,
    /**
     * The media type.
     *
     * @since 1.0.0
     */
    public val type: ContentType,
    /**
     * The bytes.
     *
     * @since 1.0.0
     */
    public val content: ByteString,
    /**
     * The content id the HTML body refers to with `cid:`.
     *
     * @since 1.0.0
     */
    public val contentId: String?,
) {
    private val identity: List<Any?> get() = listOf(filename, type, content, contentId)

    override fun equals(other: Any?): Boolean = other is ImapAttachment && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String =
        "ImapAttachment(filename=${filename.orNone()}, type=$type, content=$content, contentId=${contentId.orNone()})"
}
