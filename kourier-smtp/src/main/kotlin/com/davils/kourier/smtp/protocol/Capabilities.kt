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

internal class Capabilities(private val keywords: Map<String, List<String>>) {
    val isStartTlsOffered: Boolean get() = STARTTLS in keywords

    val isPipeliningOffered: Boolean get() = PIPELINING in keywords

    val isSmtpUtf8Offered: Boolean get() = SMTPUTF8 in keywords

    val isEightBitMimeOffered: Boolean get() = EIGHT_BIT_MIME in keywords

    val authentication: Set<String>
        get() = keywords[AUTH].orEmpty().mapTo(mutableSetOf()) { mechanism -> mechanism.uppercase() }

    val sizeLimit: Long?
        get() {
            val declared = keywords[SIZE]?.firstOrNull()
            return declared?.toLongOrNull()?.takeIf { limit -> limit > 0 }
        }

    override fun toString(): String = "Capabilities(${keywords.keys})"

    companion object {
        private const val STARTTLS: String = "STARTTLS"
        private const val PIPELINING: String = "PIPELINING"
        private const val SMTPUTF8: String = "SMTPUTF8"
        private const val EIGHT_BIT_MIME: String = "8BITMIME"
        private const val AUTH: String = "AUTH"
        private const val SIZE: String = "SIZE"
        private val separator: Regex = Regex("[ =]+")

        val NONE: Capabilities = Capabilities(emptyMap())

        fun of(reply: SmtpReply): Capabilities {
            val entries = reply.lines.drop(1).map { line -> line.trim().split(separator) }
            val named = entries.filter { words -> words.first().isNotEmpty() }
            return Capabilities(named.associate { words -> words.first().uppercase() to words.drop(1) })
        }
    }
}
