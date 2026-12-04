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

package com.davils.kourier.core.content

/**
 * A MIME media type of RFC 2045, such as `text/plain`, without parameters.
 *
 * The value is not checked when it is created; [isValid] tells whether it is a type and a subtype of the token
 * characters of RFC 6838. A mail with an invalid content type is refused.
 *
 * @property value the media type.
 * @since 1.0.0
 */
@JvmInline
public value class ContentType(public val value: String) {
    /**
     * Whether [value] is a type and a subtype of token characters.
     *
     * @since 1.0.0
     */
    public val isValid: Boolean get() = syntax.matches(value)

    /**
     * Returns the media type.
     *
     * @return [value].
     * @since 1.0.0
     */
    override fun toString(): String = value

    /**
     * The media types mails carry most often.
     *
     * @since 1.0.0
     */
    public companion object {
        private val syntax: Regex = Regex("[A-Za-z0-9][A-Za-z0-9!#$&^_.+-]*/[A-Za-z0-9][A-Za-z0-9!#$&^_.+-]*")

        /**
         * `text/plain`.
         *
         * @since 1.0.0
         */
        public val TEXT_PLAIN: ContentType = ContentType("text/plain")

        /**
         * `text/html`.
         *
         * @since 1.0.0
         */
        public val TEXT_HTML: ContentType = ContentType("text/html")

        /**
         * `text/csv`.
         *
         * @since 1.0.0
         */
        public val TEXT_CSV: ContentType = ContentType("text/csv")

        /**
         * `text/calendar`.
         *
         * @since 1.0.0
         */
        public val TEXT_CALENDAR: ContentType = ContentType("text/calendar")

        /**
         * `application/octet-stream`.
         *
         * @since 1.0.0
         */
        public val OCTET_STREAM: ContentType = ContentType("application/octet-stream")

        /**
         * `application/pdf`.
         *
         * @since 1.0.0
         */
        public val PDF: ContentType = ContentType("application/pdf")

        /**
         * `application/json`.
         *
         * @since 1.0.0
         */
        public val JSON: ContentType = ContentType("application/json")

        /**
         * `application/zip`.
         *
         * @since 1.0.0
         */
        public val ZIP: ContentType = ContentType("application/zip")

        /**
         * `image/png`.
         *
         * @since 1.0.0
         */
        public val PNG: ContentType = ContentType("image/png")

        /**
         * `image/jpeg`.
         *
         * @since 1.0.0
         */
        public val JPEG: ContentType = ContentType("image/jpeg")

        /**
         * `image/gif`.
         *
         * @since 1.0.0
         */
        public val GIF: ContentType = ContentType("image/gif")

        /**
         * `image/svg+xml`.
         *
         * @since 1.0.0
         */
        public val SVG: ContentType = ContentType("image/svg+xml")
    }
}
