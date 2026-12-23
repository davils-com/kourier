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

package com.davils.kourier.imap.search

import com.davils.kourier.imap.codec.ImapDates
import com.davils.kourier.imap.codec.UidSets
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.protocol.command.ImapArgument

internal object SearchEncoding {
    private const val CHARSET: String = "CHARSET"
    private const val UTF_8: String = "UTF-8"
    private const val ASCII_LIMIT: Int = 0x7F

    private val SYSTEM_FLAGS: Map<ImapFlag, Pair<String, String>> = mapOf(
        ImapFlag.SEEN to ("SEEN" to "UNSEEN"),
        ImapFlag.ANSWERED to ("ANSWERED" to "UNANSWERED"),
        ImapFlag.FLAGGED to ("FLAGGED" to "UNFLAGGED"),
        ImapFlag.DELETED to ("DELETED" to "UNDELETED"),
        ImapFlag.DRAFT to ("DRAFT" to "UNDRAFT"),
    )

    private val RECEIVED: Map<ImapDateRelation, String> = mapOf(
        ImapDateRelation.Before to "BEFORE",
        ImapDateRelation.On to "ON",
        ImapDateRelation.Since to "SINCE",
    )

    private val SENT: Map<ImapDateRelation, String> = mapOf(
        ImapDateRelation.Before to "SENTBEFORE",
        ImapDateRelation.On to "SENTON",
        ImapDateRelation.Since to "SENTSINCE",
    )

    fun encode(search: ImapSearch): List<ImapArgument> {
        val arguments = top(search)
        if (!isInternational(search)) return arguments
        return listOf(ImapArgument.Atom(CHARSET), ImapArgument.Atom(UTF_8)) + arguments
    }

    private fun top(search: ImapSearch): List<ImapArgument> {
        if (search !is ImapSearch.And) return keys(search)
        val criteria = search.criteria
        return criteria.flatMap(::keys).ifEmpty { keys(ImapSearch.All) }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun keys(search: ImapSearch): List<ImapArgument> = when (search) {
        is ImapSearch.All -> atoms("ALL")
        is ImapSearch.Flag -> flag(search)
        is ImapSearch.Address -> atoms(search.field.keyword) + ImapArgument.Text(search.text)
        is ImapSearch.Subject -> atoms("SUBJECT") + ImapArgument.Text(search.text)
        is ImapSearch.Body -> atoms("BODY") + ImapArgument.Text(search.text)
        is ImapSearch.Text -> atoms("TEXT") + ImapArgument.Text(search.text)
        is ImapSearch.Header -> header(search)
        is ImapSearch.Received -> atoms(RECEIVED.getValue(search.relation), ImapDates.format(search.date))
        is ImapSearch.Sent -> atoms(SENT.getValue(search.relation), ImapDates.format(search.date))
        is ImapSearch.Larger -> atoms("LARGER", search.size.bytes.toString())
        is ImapSearch.Smaller -> atoms("SMALLER", search.size.bytes.toString())
        is ImapSearch.Uids -> uids(search)
        is ImapSearch.Not -> atoms("NOT") + grouped(search.criterion)
        is ImapSearch.Or -> either(search)
        is ImapSearch.And -> grouped(search)
    }

    private fun flag(search: ImapSearch.Flag): List<ImapArgument> {
        val system = SYSTEM_FLAGS[search.flag]
        val keyword = system?.let { (set, unset) -> set.takeIf { search.isSet } ?: unset }
        if (keyword != null) return atoms(keyword)
        val name = "KEYWORD".takeIf { search.isSet } ?: "UNKEYWORD"
        return atoms(name, search.flag.value)
    }

    private fun header(search: ImapSearch.Header): List<ImapArgument> = buildList {
        addAll(atoms("HEADER"))
        add(ImapArgument.Text(search.name))
        add(ImapArgument.Text(search.text))
    }

    private fun either(search: ImapSearch.Or): List<ImapArgument> = buildList {
        addAll(atoms("OR"))
        addAll(grouped(search.left))
        addAll(grouped(search.right))
    }

    private fun uids(search: ImapSearch.Uids): List<ImapArgument> {
        if (search.uids.isEmpty()) return atoms("NOT", "ALL")
        return atoms("UID", UidSets.of(search.uids))
    }

    private fun grouped(search: ImapSearch): List<ImapArgument> {
        if (search !is ImapSearch.And) return keys(search)
        val criteria = search.criteria
        return listOf(ImapArgument.Items(criteria.flatMap(::keys)))
    }

    private fun atoms(vararg texts: String): List<ImapArgument> = texts.map(ImapArgument::Atom)

    private fun isInternational(search: ImapSearch): Boolean = textsOf(search).any { text ->
        text.any { character -> character.code > ASCII_LIMIT }
    }

    private fun textsOf(search: ImapSearch): List<String> = when (search) {
        is ImapSearch.Address -> listOf(search.text)

        is ImapSearch.Subject -> listOf(search.text)

        is ImapSearch.Body -> listOf(search.text)

        is ImapSearch.Text -> listOf(search.text)

        is ImapSearch.Header -> listOf(search.name, search.text)

        is ImapSearch.Not -> textsOf(search.criterion)

        is ImapSearch.Or -> textsOf(search.left) + textsOf(search.right)

        is ImapSearch.And -> search.criteria.flatMap(::textsOf)

        is ImapSearch.All, is ImapSearch.Flag, is ImapSearch.Received, is ImapSearch.Sent,
        is ImapSearch.Larger, is ImapSearch.Smaller, is ImapSearch.Uids,
        -> emptyList()
    }
}
