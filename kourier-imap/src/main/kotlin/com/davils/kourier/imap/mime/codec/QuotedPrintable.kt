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

import java.io.ByteArrayOutputStream

internal object QuotedPrintable {
    private const val EQUALS: Byte = '='.code.toByte()
    private const val UNDERSCORE: Byte = '_'.code.toByte()
    private const val SPACE: Int = ' '.code
    private const val CARRIAGE_RETURN: Byte = '\r'.code.toByte()
    private const val LINE_FEED: Byte = '\n'.code.toByte()
    private const val HEX: Int = 16
    private const val CRLF_LENGTH: Int = 2

    fun decode(bytes: ByteArray, isHeader: Boolean = false): ByteArray {
        val decoded = ByteArrayOutputStream(bytes.size)
        var index = 0
        while (index < bytes.size) {
            index = step(bytes = bytes, index = index, decoded = decoded, isHeader = isHeader)
        }
        return decoded.toByteArray()
    }

    private fun step(bytes: ByteArray, index: Int, decoded: ByteArrayOutputStream, isHeader: Boolean): Int {
        val byte = bytes[index]
        if (byte == EQUALS) return escaped(bytes, index, decoded)
        decoded.write(SPACE.takeIf { isHeader && byte == UNDERSCORE } ?: byte.toInt())
        return index + 1
    }

    private fun escaped(bytes: ByteArray, index: Int, decoded: ByteArrayOutputStream): Int {
        val soft = softBreakLength(bytes, index + 1)
        if (soft > 0) return index + 1 + soft
        val value = hexAt(bytes, index + 1)
        decoded.write(value ?: EQUALS.toInt())
        return index + 1 + (value?.let { CRLF_LENGTH } ?: 0)
    }

    private fun softBreakLength(bytes: ByteArray, index: Int): Int {
        if (bytes.getOrNull(index) == LINE_FEED) return 1
        val isCrLf = bytes.getOrNull(index) == CARRIAGE_RETURN && bytes.getOrNull(index + 1) == LINE_FEED
        return CRLF_LENGTH.takeIf { isCrLf } ?: 0
    }

    private fun hexAt(bytes: ByteArray, index: Int): Int? {
        if (index + 1 >= bytes.size) return null
        val text = bytes.copyOfRange(fromIndex = index, toIndex = index + 2).decodeToString()
        return text.toIntOrNull(HEX)
    }
}
