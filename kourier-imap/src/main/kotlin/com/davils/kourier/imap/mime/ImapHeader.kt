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

package com.davils.kourier.imap.mime

/**
 * A header of a parsed message, with its value decoded.
 *
 * @property name the name of the header, as the message spells it.
 * @property value the decoded value; untrusted text from the message.
 * @since 1.0.0
 */
public class ImapHeader(public val name: String, public val value: String) {
    private val identity: List<Any?> get() = listOf(name, value)

    override fun equals(other: Any?): Boolean = other is ImapHeader && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String = "ImapHeader(name=$name, value=$value)"
}
