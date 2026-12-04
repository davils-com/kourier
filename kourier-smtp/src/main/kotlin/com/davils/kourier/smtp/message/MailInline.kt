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

package com.davils.kourier.smtp.message

import com.davils.kourier.core.content.ContentType
import kotlinx.io.bytestring.ByteString

/**
 * A part of a mail that the HTML body shows inline.
 *
 * @property contentId the content id the HTML body refers to with `cid:`.
 * @property content the bytes.
 * @property type the media type.
 * @since 1.0.0
 */
public class MailInline(
    /**
     * The content id the HTML body refers to with `cid:`.
     *
     * @since 1.0.0
     */
    public val contentId: String,
    /**
     * The bytes.
     *
     * @since 1.0.0
     */
    public val content: ByteString,
    /**
     * The media type.
     *
     * @since 1.0.0
     */
    public val type: ContentType,
) {
    private val identity: List<Any?> get() = listOf(contentId, content, type)

    override fun equals(other: Any?): Boolean = other is MailInline && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String = "MailInline(contentId=$contentId, content=$content, type=$type)"
}
