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

import com.davils.kourier.core.address.MailAddress
import java.net.IDN

internal object AddressPaths {
    fun pathOf(address: MailAddress, isInternational: Boolean): String {
        if (isInternational) return address.address
        return address.localPart + "@" + asciiDomainOf(address)
    }

    fun asciiDomainOf(address: MailAddress): String {
        val domain = address.domain
        return runCatching { IDN.toASCII(domain) }.getOrDefault(domain)
    }

    fun mailboxOf(address: MailAddress, isInternational: Boolean): String {
        val path = pathOf(address, isInternational)
        val name = address.name ?: return path
        return HeaderEncoding.phrase(name) + " <" + path + ">"
    }
}
