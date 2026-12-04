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

package com.davils.kourier.smtp.mime

private const val CONTENT_TYPE: String = "Content-Type"

internal object MimeText {
    fun of(part: MimePart): String = when (part) {
        is MimePart.Leaf -> leaf(part)
        is MimePart.Multipart -> multipart(part)
    }

    private fun leaf(part: MimePart.Leaf): String = part.headers.joinToString(CRLF) + CRLF + CRLF + part.body

    private fun multipart(part: MimePart.Multipart): String {
        val header = HeaderLines.line(
            name = CONTENT_TYPE,
            value = "multipart/${part.subtype}; boundary=\"${part.boundary}\"",
        )
        val body = part.parts.joinToString(separator = "") { child -> "--${part.boundary}$CRLF${of(child)}$CRLF" }
        return header + CRLF + CRLF + body + "--${part.boundary}--"
    }
}
