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

package com.davils.kourier.imap.mime.codec

import kotlin.io.encoding.Base64

internal object EncodedWords {
    private val word: Regex = Regex("""=\?([^?\s]+)\?([BbQq])\?([^?\s]*)\?=""")

    private val gap: Regex = Regex("""(\?=)\s+(=\?)""")

    private const val BASE64: String = "B"
    private const val LANGUAGE: Char = '*'

    fun decode(text: String): String {
        if (!text.contains("=?")) return text
        val joined = text.replace(gap, "$1$2")
        return word.replace(joined) { match -> decoded(match) ?: match.value }
    }

    private fun decoded(match: MatchResult): String? {
        val (charset, encoding, encoded) = match.destructured
        val bytes = encoded.encodeToByteArray()
        val raw = runCatching { bytesOf(encoding, bytes) }.getOrNull() ?: return null
        return MimeCharsets.decode(raw, charset.substringBefore(LANGUAGE))
    }

    private fun bytesOf(encoding: String, bytes: ByteArray): ByteArray {
        if (encoding.equals(BASE64, ignoreCase = true)) return Base64.Mime.decode(bytes)
        return QuotedPrintable.decode(bytes, isHeader = true)
    }
}
