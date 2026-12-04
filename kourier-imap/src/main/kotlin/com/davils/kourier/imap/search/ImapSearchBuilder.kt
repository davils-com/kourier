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

@file:OptIn(DavilsInternal::class)

package com.davils.kourier.imap.search

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.size.DataSize
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapUid
import kotlinx.datetime.LocalDate

/**
 * Describes a search; every criterion narrows it, so several criteria must all match.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class ImapSearchBuilder internal constructor() {
    private val criteria = mutableListOf<ImapSearch>()

    /**
     * Matches messages that were read.
     *
     * @since 1.0.0
     */
    public fun seen() {
        flag(ImapFlag.SEEN)
    }

    /**
     * Matches messages that were not read.
     *
     * @since 1.0.0
     */
    public fun unseen() {
        noFlag(ImapFlag.SEEN)
    }

    /**
     * Matches flagged messages.
     *
     * @since 1.0.0
     */
    public fun flagged() {
        flag(ImapFlag.FLAGGED)
    }

    /**
     * Matches messages that are not flagged.
     *
     * @since 1.0.0
     */
    public fun unflagged() {
        noFlag(ImapFlag.FLAGGED)
    }

    /**
     * Matches messages with [flag].
     *
     * @param flag the flag.
     * @since 1.0.0
     */
    public fun flag(flag: ImapFlag) {
        criteria += ImapSearch.Flag(flag, isSet = true)
    }

    /**
     * Matches messages without [flag].
     *
     * @param flag the flag.
     * @since 1.0.0
     */
    public fun noFlag(flag: ImapFlag) {
        criteria += ImapSearch.Flag(flag, isSet = false)
    }

    /**
     * Matches messages whose From contains [text].
     *
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun from(text: String) {
        criteria += ImapSearch.Address(ImapAddressField.From, text)
    }

    /**
     * Matches messages whose To contains [text].
     *
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun to(text: String) {
        criteria += ImapSearch.Address(ImapAddressField.To, text)
    }

    /**
     * Matches messages whose Cc contains [text].
     *
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun cc(text: String) {
        criteria += ImapSearch.Address(ImapAddressField.Cc, text)
    }

    /**
     * Matches messages whose Bcc contains [text].
     *
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun bcc(text: String) {
        criteria += ImapSearch.Address(ImapAddressField.Bcc, text)
    }

    /**
     * Matches messages whose subject contains [text].
     *
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun subject(text: String) {
        criteria += ImapSearch.Subject(text)
    }

    /**
     * Matches messages whose body contains [text].
     *
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun body(text: String) {
        criteria += ImapSearch.Body(text)
    }

    /**
     * Matches messages whose headers or body contain [text].
     *
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun text(text: String) {
        criteria += ImapSearch.Text(text)
    }

    /**
     * Matches messages whose header [name] contains [text].
     *
     * @param name the name of the header.
     * @param text the text to look for; matched without case by the server.
     * @since 1.0.0
     */
    public fun header(name: String, text: String) {
        criteria += ImapSearch.Header(name, text)
    }

    /**
     * Matches messages received on or after [date].
     *
     * @param date the date.
     * @since 1.0.0
     */
    public fun since(date: LocalDate) {
        criteria += ImapSearch.Received(ImapDateRelation.Since, date)
    }

    /**
     * Matches messages received before [date].
     *
     * @param date the date.
     * @since 1.0.0
     */
    public fun before(date: LocalDate) {
        criteria += ImapSearch.Received(ImapDateRelation.Before, date)
    }

    /**
     * Matches messages received on [date].
     *
     * @param date the date.
     * @since 1.0.0
     */
    public fun on(date: LocalDate) {
        criteria += ImapSearch.Received(ImapDateRelation.On, date)
    }

    /**
     * Matches messages sent on or after [date].
     *
     * @param date the date.
     * @since 1.0.0
     */
    public fun sentSince(date: LocalDate) {
        criteria += ImapSearch.Sent(ImapDateRelation.Since, date)
    }

    /**
     * Matches messages sent before [date].
     *
     * @param date the date.
     * @since 1.0.0
     */
    public fun sentBefore(date: LocalDate) {
        criteria += ImapSearch.Sent(ImapDateRelation.Before, date)
    }

    /**
     * Matches messages larger than [size].
     *
     * @param size the size.
     * @since 1.0.0
     */
    public fun larger(size: DataSize) {
        criteria += ImapSearch.Larger(size)
    }

    /**
     * Matches messages smaller than [size].
     *
     * @param size the size.
     * @since 1.0.0
     */
    public fun smaller(size: DataSize) {
        criteria += ImapSearch.Smaller(size)
    }

    /**
     * Matches the messages of [set].
     *
     * @param uids the UIDs.
     * @since 1.0.0
     */
    public fun uids(uids: List<ImapUid>) {
        criteria += ImapSearch.Uids(uids)
    }

    /**
     * Matches messages that do not match [block].
     *
     * @param block describes it.
     * @since 1.0.0
     */
    public fun not(block: ImapSearchBuilder.() -> Unit) {
        criteria += ImapSearch.Not(searchOf(block))
    }

    /**
     * Matches messages that match [left] or [right].
     *
     * @param left the first search.
     * @param right the second search.
     * @since 1.0.0
     */
    public fun or(left: ImapSearchBuilder.() -> Unit, right: ImapSearchBuilder.() -> Unit) {
        criteria += ImapSearch.Or(left = searchOf(left), right = searchOf(right))
    }

    internal fun build(): ImapSearch {
        if (criteria.isEmpty()) return ImapSearch.All
        return criteria.singleOrNull() ?: ImapSearch.And(criteria.toList())
    }
}

/**
 * Builds the search that [block] describes.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @param block describes the search.
 * @return the search.
 * @since 1.0.0
 */
@DavilsInternal
public fun searchOf(block: ImapSearchBuilder.() -> Unit): ImapSearch {
    val builder = ImapSearchBuilder()
    builder.block()
    return builder.build()
}
