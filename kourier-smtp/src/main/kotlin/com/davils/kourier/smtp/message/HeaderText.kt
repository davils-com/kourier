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

package com.davils.kourier.smtp.message

internal object HeaderText {
    private val name: Regex = Regex("[!-9;-~]+")

    private val reserved: Set<String> = setOf(
        "from", "sender", "reply-to", "to", "cc", "bcc", "subject", "date", "message-id", "mime-version",
        "content-type", "content-transfer-encoding", "content-disposition", "content-id", "x-priority",
        "importance", "priority",
    )

    fun isSafe(text: String): Boolean = text.none { character -> character == '\r' || character == '\n' }

    fun isName(text: String): Boolean = name.matches(text)

    fun isReserved(text: String): Boolean = text.lowercase() in reserved
}
