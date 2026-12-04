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

internal object ParameterEncoding {
    private const val BYTE_MASK: Int = 0xFF
    private const val UNRESERVED: String = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!#$&+-.^_`|~"

    private val hex: HexFormat = HexFormat { upperCase = true }

    fun percentEncoded(text: String): String = text.encodeToByteArray().joinToString("") { byte -> encoded(byte) }

    private fun encoded(byte: Byte): String {
        val character = (byte.toInt() and BYTE_MASK).toChar()
        if (character in UNRESERVED) return character.toString()
        return "%" + byte.toHexString(hex)
    }
}
