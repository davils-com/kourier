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

package com.davils.kourier.imap.mime.header

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import kotlin.time.Instant

internal object MailDates {
    private val MONTHS: List<String> =
        listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    private val ZONES: Map<String, Int> = mapOf(
        "UT" to 0,
        "UTC" to 0,
        "GMT" to 0,
        "Z" to 0,
        "EST" to -500,
        "EDT" to -400,
        "CST" to -600,
        "CDT" to -500,
        "MST" to -700,
        "MDT" to -600,
        "PST" to -800,
        "PDT" to -700,
    )

    private val syntax: Regex = Regex(
        """^\s*(?:[A-Za-z]{3},)?\s*(\d{1,2})\s+([A-Za-z]{3})\s+(\d{2,4})\s+""" +
            """(\d{1,2}):(\d{2})(?::(\d{2}))?\s*([+-]\d{4}|[A-Za-z]{1,5})?""",
    )

    private const val DAY: Int = 1
    private const val MONTH: Int = 2
    private const val YEAR: Int = 3
    private const val HOUR: Int = 4
    private const val MINUTE: Int = 5
    private const val SECOND: Int = 6
    private const val ZONE: Int = 7
    private const val HUNDRED: Int = 100
    private const val TWO_DIGIT_PIVOT: Int = 50
    private const val TWENTIETH: Int = 1900
    private const val TWENTY_FIRST: Int = 2000
    private const val THREE_DIGITS: Int = 999

    fun parse(text: String?): Instant? {
        val match = text?.let(syntax::find) ?: return null
        return runCatching { instantOf(match.groupValues) }.getOrNull()
    }

    private fun instantOf(values: List<String>): Instant {
        val month = MONTHS.indexOf(values[MONTH].lowercase()) + 1
        return localOf(values, month).toInstant(offsetOf(values[ZONE]))
    }

    private fun localOf(values: List<String>, month: Int): LocalDateTime = LocalDateTime(
        year = yearOf(values[YEAR].toInt()),
        month = month,
        day = values[DAY].toInt(),
        hour = values[HOUR].toInt(),
        minute = values[MINUTE].toInt(),
        second = values[SECOND].toIntOrNull() ?: 0,
    )

    private fun yearOf(year: Int): Int {
        if (year > THREE_DIGITS) return year
        val century = TWENTY_FIRST.takeIf { year < TWO_DIGIT_PIVOT } ?: TWENTIETH
        return century + year
    }

    private fun offsetOf(zone: String): UtcOffset {
        val numeric = zone.toIntOrNull() ?: ZONES[zone.uppercase()] ?: 0
        return UtcOffset(hours = numeric / HUNDRED, minutes = numeric % HUNDRED)
    }
}
