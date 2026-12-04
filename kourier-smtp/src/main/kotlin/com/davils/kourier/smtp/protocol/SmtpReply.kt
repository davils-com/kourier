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

package com.davils.kourier.smtp.protocol

/**
 * A reply of an SMTP server of RFC 5321.
 *
 * @property code the three digit reply code.
 * @property lines the lines of the reply, without the code.
 * @since 1.0.0
 */
public class SmtpReply(public val code: Int, public val lines: List<String>) {
    /**
     * The lines joined with spaces.
     *
     * @since 1.0.0
     */
    public val text: String get() = lines.joinToString(separator = " ")

    /**
     * The enhanced status code of RFC 3463, such as `5.1.1`, or null.
     *
     * @since 1.0.0
     */
    public val enhancedStatus: String? get() = enhanced.find(lines.firstOrNull().orEmpty())?.value

    /**
     * Whether the reply is of class 2xx.
     *
     * @since 1.0.0
     */
    public val isSuccess: Boolean get() = code in SUCCESS

    /**
     * Whether the reply is of class 4xx.
     *
     * @since 1.0.0
     */
    public val isTransient: Boolean get() = code in TRANSIENT

    /**
     * Whether the reply is of class 5xx.
     *
     * @since 1.0.0
     */
    public val isPermanent: Boolean get() = code in PERMANENT

    private val identity: List<Any?> get() = listOf(code, lines)

    override fun toString(): String = "$code $text"

    override fun equals(other: Any?): Boolean = other is SmtpReply && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    private companion object {
        private val SUCCESS: IntRange = 200..299
        private val TRANSIENT: IntRange = 400..499
        private val PERMANENT: IntRange = 500..599
        private val enhanced: Regex = Regex("""^[245]\.\d{1,3}\.\d{1,3}""")
    }
}
