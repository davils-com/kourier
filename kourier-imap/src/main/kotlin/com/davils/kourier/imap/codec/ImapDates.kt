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

package com.davils.kourier.imap.codec

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal object ImapDates {
    private const val DAY: Int = 1
    private const val MONTH: Int = 2
    private const val YEAR: Int = 3
    private const val HOUR: Int = 4
    private const val MINUTE: Int = 5
    private const val SECOND: Int = 6
    private const val SIGN: Int = 7
    private const val OFFSET_HOURS: Int = 8
    private const val OFFSET_MINUTES: Int = 9
    private const val MINUS: String = "-"
    private const val DIGITS: Int = 2

    private val MONTHS: List<String> =
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    private val dateTime: Regex =
        Regex("""^\s*(\d{1,2})-([A-Za-z]{3})-(\d{4}) (\d{2}):(\d{2}):(\d{2}) ([+-])(\d{2})(\d{2})$""")

    fun parse(text: String): Instant? {
        val values = dateTime.find(text)?.groupValues ?: return null
        return runCatching { instantOf(values) }.getOrNull()
    }

    fun format(instant: Instant): String {
        val utc = instant.toLocalDateTime(TimeZone.UTC)
        val time = listOf(utc.hour, utc.minute, utc.second).joinToString(":") { part -> part.twoDigits() }
        return "${utc.day.twoDigits()}-${MONTHS[utc.month.number - 1]}-${utc.year} $time +0000"
    }

    fun format(date: LocalDate): String = "${date.day}-${MONTHS[date.month.number - 1]}-${date.year}"

    private fun instantOf(values: List<String>): Instant {
        val month = MONTHS.indexOfFirst { name -> name.equals(values[MONTH], ignoreCase = true) } + 1
        val local = LocalDateTime(
            year = values[YEAR].toInt(),
            month = month,
            day = values[DAY].toInt(),
            hour = values[HOUR].toInt(),
            minute = values[MINUTE].toInt(),
            second = values[SECOND].toInt(),
        )
        return local.toInstant(
            offsetOf(
                sign = values[SIGN],
                hours = values[OFFSET_HOURS].toInt(),
                minutes = values[OFFSET_MINUTES].toInt(),
            ),
        )
    }

    private fun offsetOf(sign: String, hours: Int, minutes: Int): UtcOffset {
        val factor = (-1).takeIf { sign == MINUS } ?: 1
        return UtcOffset(hours = factor * hours, minutes = factor * minutes)
    }

    private fun Int.twoDigits(): String = toString().padStart(DIGITS, '0')
}
