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

internal object DotStuffing {
    private const val DOT: Byte = '.'.code.toByte()
    private const val LINE_FEED: Byte = '\n'.code.toByte()

    val TERMINATOR: ByteArray = ".\r\n".encodeToByteArray()

    fun stuffed(data: ByteArray): ByteArray {
        val starts = data.indices.filter { index -> data[index] == DOT && startsLine(data, index) }.toSet()
        if (starts.isEmpty()) return data
        val stuffed = ByteArray(data.size + starts.size)
        var target = 0
        data.forEachIndexed { index, byte ->
            if (index in starts) stuffed[target++] = DOT
            stuffed[target++] = byte
        }
        return stuffed
    }

    private fun startsLine(data: ByteArray, index: Int): Boolean = index == 0 || data[index - 1] == LINE_FEED
}
