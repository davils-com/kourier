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

import com.davils.kore.core.size.DataSize
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

/**
 * The limits of what an IMAP server may send, built by [ImapLimitsBuilder]. They protect the client from servers that
 * send too much.
 *
 * @since 1.0.0
 */
public class ImapLimits internal constructor(builder: ImapLimitsBuilder) : Validatable {
    /**
     * The largest literal, such as a whole message, the client reads.
     *
     * @since 1.0.0
     */
    public val maxMessageSize: DataSize = builder.maxMessageSize

    /**
     * The longest line the client reads.
     *
     * @since 1.0.0
     */
    public val maxLineLength: DataSize = builder.maxLineLength

    /**
     * The most MIME parts a message may have.
     *
     * @since 1.0.0
     */
    public val maxParts: Int = builder.maxParts

    /**
     * The deepest MIME parts and body structures may nest.
     *
     * @since 1.0.0
     */
    public val maxDepth: Int = builder.maxDepth

    override fun ValidationScope.validate() {
        checkRange(::maxMessageSize, maxMessageSize.bytes, 1L..Int.MAX_VALUE)
        checkRange(::maxLineLength, maxLineLength.bytes, MIN_LINE..Int.MAX_VALUE)
        checkRange(::maxParts, maxParts.toLong(), 1L..Int.MAX_VALUE)
        checkRange(::maxDepth, maxDepth.toLong(), 1L..MAX_DEPTH)
    }

    override fun toString(): String = "ImapLimits(maxMessageSize=$maxMessageSize, maxLineLength=$maxLineLength, " +
        "maxParts=$maxParts, maxDepth=$maxDepth)"

    private companion object {
        private const val MIN_LINE: Long = 1024L
        private const val MAX_DEPTH: Long = 256L
    }
}
