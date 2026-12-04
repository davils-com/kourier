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

package com.davils.kourier.imap.protocol.response

internal object LiteralMarker {
    private const val CLOSING: Byte = '}'.code.toByte()
    private const val MAX_MARKER: Int = 22

    private val marker: Regex = Regex("""\{(\d{1,18})\+?}$""")

    fun sizeOf(line: ByteArray): Long? {
        if (line.lastOrNull() != CLOSING) return null
        val bytes = line.copyOfRange(fromIndex = maxOf(a = 0, b = line.size - MAX_MARKER), toIndex = line.size)
        val tail = bytes.decodeToString()
        return marker.find(tail)?.run { groupValues[1].toLong() }
    }
}
