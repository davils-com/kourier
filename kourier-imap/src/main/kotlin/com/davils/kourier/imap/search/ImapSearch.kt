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

import com.davils.kore.core.size.DataSize
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapUid
import kotlinx.datetime.LocalDate

/**
 * A search of RFC 9051, built with [ImapSearchBuilder]. Values are sent as literals or quoted strings, never as raw
 * command text.
 *
 * @since 1.0.0
 */
public sealed interface ImapSearch {
    /**
     * Every message.
     *
     * @since 1.0.0
     */
    public object All : ImapSearch {
        override fun toString(): String = "All"
    }

    /**
     * Messages with or without a flag.
     *
     * @property flag the flag.
     * @property isSet whether the flag must be set or must not be set.
     * @since 1.0.0
     */
    public class Flag(public val flag: ImapFlag, public val isSet: Boolean) : ImapSearch {
        private val identity: List<Any?> get() = listOf(flag, isSet)

        override fun equals(other: Any?): Boolean = other is Flag && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Flag(flag=$flag, isSet=$isSet)"
    }

    /**
     * Messages whose address header contains a text.
     *
     * @property field the address header.
     * @property text the text to look for.
     * @since 1.0.0
     */
    public class Address(public val field: ImapAddressField, public val text: String) : ImapSearch {
        private val identity: List<Any?> get() = listOf(this.field, text)

        override fun equals(other: Any?): Boolean = other is Address && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Address(field=$field, text=$text)"
    }

    /**
     * Messages whose subject contains a text.
     *
     * @property text the text to look for.
     * @since 1.0.0
     */
    public class Subject(public val text: String) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is Subject && text == other.text

        override fun hashCode(): Int = text.hashCode()

        override fun toString(): String = "Subject(text=$text)"
    }

    /**
     * Messages whose body contains a text.
     *
     * @property text the text to look for.
     * @since 1.0.0
     */
    public class Body(public val text: String) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is Body && text == other.text

        override fun hashCode(): Int = text.hashCode()

        override fun toString(): String = "Body(text=$text)"
    }

    /**
     * Messages whose headers or body contain a text.
     *
     * @property text the text to look for.
     * @since 1.0.0
     */
    public class Text(public val text: String) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is Text && text == other.text

        override fun hashCode(): Int = text.hashCode()

        override fun toString(): String = "Text(text=$text)"
    }

    /**
     * Messages whose header contains a text.
     *
     * @property name the name of the header.
     * @property text the text to look for.
     * @since 1.0.0
     */
    public class Header(public val name: String, public val text: String) : ImapSearch {
        private val identity: List<Any?> get() = listOf(name, text)

        override fun equals(other: Any?): Boolean = other is Header && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Header(name=$name, text=$text)"
    }

    /**
     * Messages received before, on or since a date.
     *
     * @property relation how the date relates to the date of the message.
     * @property date the date of the message, or null.
     * @since 1.0.0
     */
    public class Received(public val relation: ImapDateRelation, public val date: LocalDate) : ImapSearch {
        private val identity: List<Any?> get() = listOf(relation, date)

        override fun equals(other: Any?): Boolean = other is Received && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Received(relation=$relation, date=$date)"
    }

    /**
     * Messages sent before, on or since a date.
     *
     * @property relation how the date relates to the date of the message.
     * @property date the date of the message, or null.
     * @since 1.0.0
     */
    public class Sent(public val relation: ImapDateRelation, public val date: LocalDate) : ImapSearch {
        private val identity: List<Any?> get() = listOf(relation, date)

        override fun equals(other: Any?): Boolean = other is Sent && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Sent(relation=$relation, date=$date)"
    }

    /**
     * Messages larger than a size.
     *
     * @property size the size in bytes.
     * @since 1.0.0
     */
    public class Larger(public val size: DataSize) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is Larger && size == other.size

        override fun hashCode(): Int = size.hashCode()

        override fun toString(): String = "Larger(size=$size)"
    }

    /**
     * Messages smaller than a size.
     *
     * @property size the size in bytes.
     * @since 1.0.0
     */
    public class Smaller(public val size: DataSize) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is Smaller && size == other.size

        override fun hashCode(): Int = size.hashCode()

        override fun toString(): String = "Smaller(size=$size)"
    }

    /**
     * Messages of a set.
     *
     * @property uids the UIDs.
     * @since 1.0.0
     */
    public class Uids(public val uids: List<ImapUid>) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is Uids && uids == other.uids

        override fun hashCode(): Int = uids.hashCode()

        override fun toString(): String = "Uids(uids=$uids)"
    }

    /**
     * Messages that do not match a search.
     *
     * @property criterion the search that must not match.
     * @since 1.0.0
     */
    public class Not(public val criterion: ImapSearch) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is Not && criterion == other.criterion

        override fun hashCode(): Int = criterion.hashCode()

        override fun toString(): String = "Not(criterion=$criterion)"
    }

    /**
     * Messages that match either search.
     *
     * @property left the first search.
     * @property right the second search.
     * @since 1.0.0
     */
    public class Or(public val left: ImapSearch, public val right: ImapSearch) : ImapSearch {
        private val identity: List<Any?> get() = listOf(left, right)

        override fun equals(other: Any?): Boolean = other is Or && identity == other.identity

        override fun hashCode(): Int = identity.hashCode()

        override fun toString(): String = "Or(left=$left, right=$right)"
    }

    /**
     * Messages that match every search.
     *
     * @property criteria the searches that must all match.
     * @since 1.0.0
     */
    public class And(public val criteria: List<ImapSearch>) : ImapSearch {
        override fun equals(other: Any?): Boolean = other is And && criteria == other.criteria

        override fun hashCode(): Int = criteria.hashCode()

        override fun toString(): String = "And(criteria=$criteria)"
    }
}
