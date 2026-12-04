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

package com.davils.kourier.imap.protocol

import com.davils.kourier.imap.protocol.response.ServerResponse
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.textOrNull

internal class Capabilities(private val names: Set<String>) {
    val isStartTlsOffered: Boolean get() = STARTTLS in names

    val isLoginDisabled: Boolean get() = LOGINDISABLED in names

    val isSaslIrOffered: Boolean get() = SASL_IR in names

    val isLiteralPlusOffered: Boolean get() = LITERAL_PLUS in names

    val isIdleOffered: Boolean get() = IDLE in names

    val isMoveOffered: Boolean get() = MOVE in names

    val isUidPlusOffered: Boolean get() = UIDPLUS in names

    val isUnselectOffered: Boolean get() = UNSELECT in names

    val authentication: Set<String>
        get() = names.filter { name -> name.startsWith(AUTH) }.mapTo(mutableSetOf()) { name -> name.removePrefix(AUTH) }

    val appendLimit: Long?
        get() {
            val declared = names.firstOrNull { name -> name.startsWith(APPENDLIMIT) } ?: return null
            return declared.removePrefix(APPENDLIMIT).toLongOrNull()
        }

    override fun toString(): String = "Capabilities($names)"

    companion object {
        const val STARTTLS: String = "STARTTLS"
        const val MOVE: String = "MOVE"
        const val UIDPLUS: String = "UIDPLUS"
        private const val LOGINDISABLED: String = "LOGINDISABLED"
        private const val SASL_IR: String = "SASL-IR"
        private const val LITERAL_PLUS: String = "LITERAL+"
        private const val IDLE: String = "IDLE"
        private const val UNSELECT: String = "UNSELECT"
        private const val AUTH: String = "AUTH="
        private const val APPENDLIMIT: String = "APPENDLIMIT="
        private const val CAPABILITY: String = "CAPABILITY"

        val NONE: Capabilities = Capabilities(emptySet())

        fun of(words: List<String>): Capabilities = Capabilities(
            words.mapTo(mutableSetOf()) { word -> word.uppercase() },
        )

        fun ofCode(response: ImapResponse): Capabilities? {
            val code = response.code?.takeIf { found -> found.name == CAPABILITY } ?: return null
            val words = code.text.orEmpty().split(' ')
            return of(words.filter { word -> word.isNotEmpty() })
        }

        fun ofResponses(responses: List<ServerResponse>): Capabilities? {
            val data = responses.filterIsInstance<ServerResponse.Data>().lastOrNull { found ->
                found.name == CAPABILITY
            }
            return data?.let { found -> of(found.values.mapNotNull(ImapValue::textOrNull)) }
        }
    }
}
