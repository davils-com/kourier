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

internal object QuotedPrintable {
    private const val MAX_CONTENT: Int = 75
    private const val SPACE: Int = 0x20
    private const val TAB: Int = 0x09
    private const val EQUALS: Int = 0x3D
    private const val FIRST_PRINTABLE: Int = 0x21
    private const val LAST_PRINTABLE: Int = 0x7E
    private const val BYTE_MASK: Int = 0xFF
    private const val SOFT_BREAK: String = "=\r\n"

    private val hex: HexFormat = HexFormat { upperCase = true }

    fun encode(text: String): String = text.lines().joinToString(CRLF) { line -> wrapped(tokensOf(line)) }

    private fun tokensOf(line: String): List<String> {
        val bytes = line.encodeToByteArray()
        return bytes.mapIndexed { index, byte -> tokenOf(byte.toInt() and BYTE_MASK, index == bytes.lastIndex) }
    }

    private fun tokenOf(code: Int, isLast: Boolean): String {
        val isBlank = code == SPACE || code == TAB
        val isInnerBlank = isBlank && !isLast
        val isPrintable = code in FIRST_PRINTABLE..LAST_PRINTABLE && code != EQUALS
        if (isInnerBlank || isPrintable) return code.toChar().toString()
        return "=" + code.toByte().toHexString(hex)
    }

    private fun wrapped(tokens: List<String>): String {
        val output = StringBuilder()
        var width = 0
        tokens.forEach { token ->
            if (width + token.length > MAX_CONTENT) {
                output.append(SOFT_BREAK)
                width = 0
            }
            output.append(token)
            width += token.length
        }
        return output.toString()
    }
}
