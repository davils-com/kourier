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

internal object HeaderLines {
    private const val MAX_LINE: Int = 78
    private const val SPACE: String = " "

    fun line(name: String, value: String): String {
        val line = "$name: $value"
        if (line.length <= MAX_LINE || line.contains(CRLF)) return line
        return folded(line)
    }

    private fun folded(line: String): String {
        val words = line.split(SPACE)
        val lines = words.drop(1).fold(listOf(words.first())) { folded, word -> appended(folded, word) }
        return lines.joinToString(CRLF + SPACE)
    }

    private fun appended(lines: List<String>, word: String): List<String> {
        val extended = lines.last() + SPACE + word
        if (extended.length >= MAX_LINE) return lines + word
        return lines.dropLast(1) + extended
    }
}
