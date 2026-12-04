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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

private const val YEAR: Int = 2026
private const val MONTH: Int = 11
private const val DAY: Int = 1

class ImapDatesTest : FunSpec({
    context("internal dates") {
        test("are read with their offset") {
            ImapDates.parse("17-Jul-1996 02:44:25 -0700") shouldBe Instant.parse("1996-07-17T09:44:25Z")
            ImapDates.parse(" 1-Nov-2026 08:30:00 +0100") shouldBe Instant.parse("2026-11-01T07:30:00Z")
        }

        test("are refused when they cannot be read") {
            ImapDates.parse("17-Foo-1996 02:44:25 -0700").shouldBeNull()
            ImapDates.parse("31-Feb-1996 02:44:25 +0000").shouldBeNull()
            ImapDates.parse("yesterday").shouldBeNull()
        }

        test("are written in utc") {
            ImapDates.format(Instant.parse("2026-11-01T07:05:09Z")) shouldBe "01-Nov-2026 07:05:09 +0000"
        }
    }

    context("search dates") {
        test("are written without a leading zero") {
            ImapDates.format(LocalDate(year = YEAR, month = MONTH, day = DAY)) shouldBe "1-Nov-2026"
        }
    }
})
