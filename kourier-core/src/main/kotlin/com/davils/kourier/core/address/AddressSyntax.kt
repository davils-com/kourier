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

package com.davils.kourier.core.address

internal object AddressSyntax {
    private const val MAX_ADDRESS: Int = 254
    private const val MAX_LOCAL_PART: Int = 64
    private const val MAX_LABEL: Int = 63
    private const val ATOM: String = """[\p{L}\p{N}!#$%&'*+/=?^_`{|}~-]+"""
    private const val LABEL: String = """[\p{L}\p{N}](?:[\p{L}\p{N}-]*[\p{L}\p{N}])?"""

    private val localPart: Regex = Regex("""$ATOM(?:\.$ATOM)*""")

    private val label: Regex = Regex(LABEL)

    fun isValid(address: String): Boolean {
        val at = address.lastIndexOf('@')
        if (at <= 0 || address.length > MAX_ADDRESS) return false
        return isLocalPart(address.substring(startIndex = 0, endIndex = at)) && isDomain(address.substring(at + 1))
    }

    fun isDomain(domain: String): Boolean {
        val labels = domain.split('.')
        return domain.isNotEmpty() && labels.all { part -> part.length <= MAX_LABEL && label.matches(part) }
    }

    fun isSingleLine(text: String): Boolean = text.none { character -> character == '\r' || character == '\n' }

    private fun isLocalPart(local: String): Boolean = local.length <= MAX_LOCAL_PART && localPart.matches(local)
}
