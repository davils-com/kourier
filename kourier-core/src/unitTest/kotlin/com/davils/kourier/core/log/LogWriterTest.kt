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

package com.davils.kourier.core.log

import com.davils.kheck.api.LogLevel
import com.davils.kheck.testing.RecordingLogger
import com.davils.kore.core.annotation.DavilsInternal
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe

class LogWriterTest : FunSpec({
    context("a working logger") {
        test("receives records at enabled levels with their fields") {
            val logger = RecordingLogger(threshold = LogLevel.Info)
            val writer = LogWriter(logger)

            writer.write(LogLevel.Debug) { "hidden" }
            writer.write(LogLevel.Info) {
                field(name = "server", value = "mail.example:587")
                "visible"
            }

            logger.messages shouldBe listOf("visible")
            writer.isEnabled(LogLevel.Info).shouldBeTrue()
            writer.isEnabled(LogLevel.Debug).shouldBeFalse()
            writer.failures shouldBe 0L
        }

        test("hands out child writers below its own name") {
            val logger = RecordingLogger()

            val child = LogWriter(logger).child("smtp")
            child.write(LogLevel.Info) { "child" }

            val entry = logger.entries.single()
            entry.logger.value shouldBe "smtp"
        }
    }

    context("a failing logger") {
        test("never breaks the caller and is counted") {
            val writer = LogWriter(FailingLogger)

            writer.write(LogLevel.Error) { "lost" }
            writer.isEnabled(LogLevel.Error).shouldBeFalse()
            val child = writer.child("broken")
            child.write(LogLevel.Error) { "also lost" }

            writer.failures shouldBe 2L
        }
    }

    context("the default logger") {
        test("writes nothing") {
            val writer = LogWriter()

            writer.write(LogLevel.Error) { "nowhere" }

            writer.failures shouldBe 0L
        }
    }
})
