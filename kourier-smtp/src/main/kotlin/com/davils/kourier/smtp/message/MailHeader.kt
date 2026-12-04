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

/**
 * A header of a mail that is not set by Kourier.
 *
 * @property name the field name of the header.
 * @property value the value of the header; a single line.
 * @since 1.0.0
 */
public class MailHeader(public val name: String, public val value: String) {
    private val identity: List<Any?> get() = listOf(name, value)

    override fun equals(other: Any?): Boolean = other is MailHeader && identity == other.identity

    override fun hashCode(): Int = identity.hashCode()

    override fun toString(): String = "MailHeader(name=$name, value=$value)"
}
