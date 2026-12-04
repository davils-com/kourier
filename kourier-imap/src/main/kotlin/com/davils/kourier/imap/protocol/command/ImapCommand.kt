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

package com.davils.kourier.imap.protocol.command

internal data class ImapCommand(val name: String, val arguments: List<ImapArgument> = emptyList()) {
    val isSensitive: Boolean get() = name in SENSITIVE

    override fun toString(): String = "$name ****".takeIf { isSensitive } ?: "$name $arguments"

    companion object {
        const val LOGIN: String = "LOGIN"

        const val AUTHENTICATE: String = "AUTHENTICATE"

        private val SENSITIVE: Set<String> = setOf(LOGIN, AUTHENTICATE)

        fun of(name: String, vararg arguments: ImapArgument): ImapCommand = ImapCommand(name, arguments.toList())
    }
}
