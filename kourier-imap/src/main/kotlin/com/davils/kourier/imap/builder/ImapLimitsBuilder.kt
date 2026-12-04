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

package com.davils.kourier.imap.builder

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.mebibytes

/**
 * Configures the limits of what an IMAP server may send; every limit must be positive.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ImapLimitsBuilder internal constructor() : ValidatingBuilder<ImapLimits>() {
    override val subject: String get() = "imap limits"

    /**
     * The largest literal, such as a whole message, the client reads.
     *
     * @since 1.0.0
     */
    public var maxMessageSize: DataSize = DEFAULT_MAX_MESSAGE_SIZE

    /**
     * The longest line the client reads.
     *
     * @since 1.0.0
     */
    public var maxLineLength: DataSize = DEFAULT_MAX_LINE_LENGTH

    /**
     * The most MIME parts a message may have.
     *
     * @since 1.0.0
     */
    public var maxParts: Int = DEFAULT_MAX_PARTS

    /**
     * The deepest MIME parts and body structures may nest.
     *
     * @since 1.0.0
     */
    public var maxDepth: Int = DEFAULT_MAX_DEPTH

    override fun assemble(): ImapLimits = ImapLimits(this)

    /**
     * The defaults of the builder.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default for maxMessageSize: 64 MiB.
         *
         * @since 1.0.0
         */
        public val DEFAULT_MAX_MESSAGE_SIZE: DataSize = 64.mebibytes

        /**
         * The default for maxLineLength: 1 MiB.
         *
         * @since 1.0.0
         */
        public val DEFAULT_MAX_LINE_LENGTH: DataSize = 1.mebibytes

        /**
         * The default for maxParts: 512.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_MAX_PARTS: Int = 512

        /**
         * The default for maxDepth: 32.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_MAX_DEPTH: Int = 32
    }
}
