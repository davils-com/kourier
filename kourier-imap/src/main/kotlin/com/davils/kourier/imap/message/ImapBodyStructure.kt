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

/**
 * The MIME structure of a message, as the server describes it with BODYSTRUCTURE.
 *
 * @since 1.0.0
 */
public sealed interface ImapBodyStructure {
    /**
     * The section of the part, such as `1.2`, for reading it with [com.davils.kourier.imap.ImapMailboxReader.part].
     *
     * @since 1.0.0
     */
    public val section: String

    /**
     * The media type.
     *
     * @since 1.0.0
     */
    public val type: ContentType

    /**
     * The parameters of the content type.
     *
     * @since 1.0.0
     */
    public val parameters: Map<String, String>

    /**
     * The leaves of the structure, depth first.
     *
     * @since 1.0.0
     */
    public val parts: List<Part>

    /**
     * A part that holds content.
     *
     * @property section the section of the part, such as `1.2`, for reading it with
     * [com.davils.kourier.imap.ImapMailboxReader.part].
     * @property type the media type.
     * @property parameters the parameters of the content type.
     * @property id the content id, or null.
     * @property description the content description, or null.
     * @property encoding the transfer encoding.
     * @property size the size in bytes.
     * @property disposition the content disposition, or null.
     * @property nested the structure of an attached message, or null.
     * @since 1.0.0
     */
    public class Part(
        override val section: String,
        override val type: ContentType,
        override val parameters: Map<String, String>,
        /**
         * The content id, or null.
         *
         * @since 1.0.0
         */
        public val id: String?,
        /**
         * The content description, or null.
         *
         * @since 1.0.0
         */
        public val description: String?,
        /**
         * The transfer encoding.
         *
         * @since 1.0.0
         */
        public val encoding: String,
        /**
         * The size in bytes.
         *
         * @since 1.0.0
         */
        public val size: Long,
        /**
         * The content disposition, or null.
         *
         * @since 1.0.0
         */
        public val disposition: ImapDisposition?,
        /**
         * The structure of an attached message, or null.
         *
         * @since 1.0.0
         */
        public val nested: ImapBodyStructure?,
    ) : ImapBodyStructure {
        /**
         * The file name, or null.
         *
         * @since 1.0.0
         */
        public val filename: String? get() = disposition?.filename ?: parameters[NAME]

        /**
         * Whether the part is an attachment.
         *
         * @since 1.0.0
         */
        public val isAttachment: Boolean get() = disposition?.isAttachment == true || filename != null

        override val parts: List<Part> get() = listOf(this) + nested?.parts.orEmpty()

        private val identity: List<Any?>
            get() = listOf(
                section,
                type,
                parameters,
                id,
                description,
                encoding,
                size,
                disposition,
                nested,
            )

        override fun equals(other: Any?): Boolean = other is Part && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String =
            "Part(section=$section, type=$type, parameters=$parameters, id=${id.orNone()}, " +
                "description=${description.orNone()}, encoding=$encoding, size=$size, " +
                "disposition=${disposition.orNone()}, nested=${nested.orNone()})"

        private companion object {
            private const val NAME: String = "name"
        }
    }

    /**
     * A part that holds other parts.
     *
     * @property section the section of the part, such as `1.2`, for reading it with
     * [com.davils.kourier.imap.ImapMailboxReader.part].
     * @property type the media type.
     * @property parameters the parameters of the content type.
     * @property children the parts it holds.
     * @since 1.0.0
     */
    public class Multipart(
        override val section: String,
        override val type: ContentType,
        override val parameters: Map<String, String>,
        /**
         * The parts it holds.
         *
         * @since 1.0.0
         */
        public val children: List<ImapBodyStructure>,
    ) : ImapBodyStructure {
        override val parts: List<Part> get() = children.flatMap { child -> child.parts }

        private val identity: List<Any?> get() = listOf(section, type, parameters, children)

        override fun equals(other: Any?): Boolean = other is Multipart && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String =
            "Multipart(section=$section, type=$type, parameters=$parameters, children=$children)"
    }
}
