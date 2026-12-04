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

internal object TransferEncodings {
    private const val BASE64: String = "base64"
    private const val QUOTED_PRINTABLE: String = "quoted-printable"

    private val decoders: Map<String, (ByteArray) -> ByteArray> = mapOf(
        BASE64 to ::base64,
        QUOTED_PRINTABLE to { bytes -> QuotedPrintable.decode(bytes) },
    )

    fun decode(encoding: String?, bytes: ByteArray): ByteArray {
        val trimmed = encoding.orEmpty().trim()
        val decoder = decoders[trimmed.lowercase()] ?: return bytes
        return decoder(bytes)
    }

    private fun base64(bytes: ByteArray): ByteArray = runCatching { Base64.Mime.decode(bytes) }.getOrDefault(bytes)
}
