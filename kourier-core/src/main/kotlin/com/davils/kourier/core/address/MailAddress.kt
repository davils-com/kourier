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

private const val NONE: String = "none"

/**
 * A mail address with an optional display name, such as `Jane Doe <jane@example.com>`.
 *
 * The address is not checked when it is created; [isValid] tells whether it is a single line address of RFC 5322
 * with at most 254 characters, a local part of at most 64 characters and a domain of labels of at most 63 characters.
 * The SMTP and IMAP clients refuse an address that is not valid. The class is immutable and safe to share.
 *
 * @property address the address itself, such as `jane@example.com`.
 * @property name the display name, or null for none.
 * @since 1.0.0
 */
public class MailAddress(public val address: String, public val name: String? = null) {
    /**
     * The part of [address] before the last `@`.
     *
     * @since 1.0.0
     */
    public val localPart: String get() = address.substringBeforeLast(AT)

    /**
     * The part of [address] after the last `@`, or the empty string if there is none.
     *
     * @since 1.0.0
     */
    public val domain: String get() = address.substringAfterLast(AT, missingDelimiterValue = "")

    /**
     * Whether [address] is a valid address and [name] holds no line break.
     *
     * @since 1.0.0
     */
    public val isValid: Boolean get() = AddressSyntax.isValid(address) && AddressSyntax.isSingleLine(name.orEmpty())

    /**
     * Whether the local part holds characters beyond ASCII, which needs the SMTPUTF8 extension of RFC 6531.
     *
     * @since 1.0.0
     */
    public val isInternational: Boolean get() = localPart.any { character -> character.code > ASCII_LIMIT }

    /**
     * Compares the address and the display name.
     *
     * @param other the object to compare with.
     * @return true if [other] is a mail address with the same address and display name.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is MailAddress && address == other.address && name == other.name

    /**
     * Hashes the address and the display name.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = HASH_FACTOR * address.hashCode() + name.hashCode()

    /**
     * Renders the address with its display name.
     *
     * @return the rendered address.
     * @since 1.0.0
     */
    override fun toString(): String = "MailAddress(address=$address, name=${name ?: NONE})"

    private companion object {
        private const val AT: Char = '@'
        private const val ASCII_LIMIT: Int = 127
        private const val HASH_FACTOR: Int = 31
    }
}
