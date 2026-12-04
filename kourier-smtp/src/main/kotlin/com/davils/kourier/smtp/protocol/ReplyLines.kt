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

internal object ReplyLines {
    private const val CODE_LENGTH: Int = 3
    private const val CONTINUATION: Char = '-'

    private val syntax: Regex = Regex("""\d{3}(?:[ -].*)?""")

    fun isLast(line: String): Boolean = line.getOrNull(CODE_LENGTH) != CONTINUATION

    fun parse(lines: List<String>): SmtpReply {
        val malformed = lines.firstOrNull { line -> !syntax.matches(line) }
        if (malformed != null) throw SmtpProtocolException("The server sent a malformed reply line")
        val codes = lines.map { line -> line.take(CODE_LENGTH) }
        if (codes.toSet().size != 1) throw SmtpProtocolException("The server mixed reply codes in one reply")
        return SmtpReply(code = codes.first().toInt(), lines = lines.map { line -> line.drop(CODE_LENGTH + 1) })
    }
}
