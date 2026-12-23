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

package com.davils.kourier.testing.imap.memory

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.imap.search.ImapAddressField
import com.davils.kourier.imap.search.ImapDateRelation
import com.davils.kourier.imap.search.ImapSearch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal object SearchMatcher {
    @Suppress("CyclomaticComplexMethod")
    fun matches(search: ImapSearch, message: InMemoryMessage): Boolean = when (search) {
        is ImapSearch.All -> {
            true
        }

        is ImapSearch.Flag -> {
            search.flag in message.flags == search.isSet
        }

        is ImapSearch.Address -> {
            addressesOf(search.field, message).any { text -> text.contains(search.text, true) }
        }

        is ImapSearch.Subject -> {
            contains(text = message.mail.subject, part = search.text)
        }

        is ImapSearch.Body -> {
            contains(text = bodyOf(message), part = search.text)
        }

        is ImapSearch.Text -> {
            contains(text = textOf(message), part = search.text)
        }

        is ImapSearch.Header -> {
            headerOf(
                message,
                search.name,
            ).any { value -> contains(text = value, part = search.text) }
        }

        is ImapSearch.Received -> {
            related(
                relation = search.relation,
                actual = dateOf(message.internalDate),
                expected = search.date,
            )
        }

        is ImapSearch.Sent -> {
            sent(search, message)
        }

        is ImapSearch.Larger -> {
            message.content.size > search.size.bytes
        }

        is ImapSearch.Smaller -> {
            message.content.size < search.size.bytes
        }

        is ImapSearch.Uids -> {
            message.uid in search.uids
        }

        is ImapSearch.Not -> {
            !matches(search.criterion, message)
        }

        is ImapSearch.Or -> {
            matches(search.left, message) || matches(search.right, message)
        }

        is ImapSearch.And -> {
            search.criteria.all { criterion -> matches(criterion, message) }
        }
    }

    private fun sent(search: ImapSearch.Sent, message: InMemoryMessage): Boolean {
        val date = message.mail.date ?: return false
        return related(relation = search.relation, actual = dateOf(date), expected = search.date)
    }

    private fun contains(text: String?, part: String): Boolean = text.orEmpty().contains(part, ignoreCase = true)

    private fun headerOf(message: InMemoryMessage, name: String): List<String> = message.mail.headers.all(name)

    private fun addressesOf(field: ImapAddressField, message: InMemoryMessage): List<String> {
        val mail = message.mail
        val addresses = when (field) {
            ImapAddressField.From -> mail.from
            ImapAddressField.To -> mail.to
            ImapAddressField.Cc -> mail.cc
            ImapAddressField.Bcc -> emptyList()
        }
        return addresses.map(::textOf)
    }

    private fun textOf(address: MailAddress): String = listOfNotNull(
        address.name,
        address.address,
    ).joinToString(" ")

    private fun bodyOf(message: InMemoryMessage): String {
        val mail = message.mail
        return listOfNotNull(mail.text, mail.html).joinToString(" ")
    }

    private fun textOf(message: InMemoryMessage): String {
        val headers = message.mail.headers.entries
        val rendered = headers.joinToString(" ") { header -> "${header.name}: ${header.value}" }
        return "$rendered ${bodyOf(message)}"
    }

    private fun dateOf(instant: Instant): LocalDate = instant.toLocalDateTime(TimeZone.UTC).date

    private fun related(relation: ImapDateRelation, actual: LocalDate, expected: LocalDate): Boolean = when (relation) {
        ImapDateRelation.Before -> actual < expected
        ImapDateRelation.On -> actual == expected
        ImapDateRelation.Since -> actual >= expected
    }
}
