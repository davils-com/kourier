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

package com.davils.kourier.core.failure

import com.davils.knot.failure.failures
import com.davils.knot.testing.RecordingFailureSink
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.kheck.LogLevel
import com.davils.kourier.core.log.LogWriter
import com.davils.kourier.core.log.RecordingLogger
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val KIND: String = "kourier-imap"

class FailureReporterTest : FunSpec({
    context("without a handler") {
        test("logs the failure at error without throwing") {
            val logger = RecordingLogger()
            val reporter = FailureReporter(
                handler = null,
                kind = "kourier-smtp",
                name = "smtp",
                log = LogWriter(logger),
            )

            reporter.report(IllegalStateException("boom"))

            val entry = logger.entries.single()
            entry.level shouldBe LogLevel.Error
            entry.event.message shouldBe "An unexpected failure occurred"
        }
    }

    context("with a handler of knot") {
        test("submits the failure as one of the component") {
            val sink = RecordingFailureSink()
            val scope = CoroutineScope(SupervisorJob())
            failures(scope) { sinks { sink("recording", sink) } }.use { handler ->
                val reporter = FailureReporter(handler = handler, kind = KIND, name = "imap", log = LogWriter())

                reporter.report(IllegalStateException("boom"))
                handler.drain()
            }

            sink.reports shouldHaveSize 1
            val failure = sink.reports.single().failure
            failure.origin.kind shouldBe KIND
            scope.cancel()
        }

        test("catches what escapes a coroutine") {
            val logger = RecordingLogger()
            val reporter = FailureReporter(
                handler = null,
                kind = "kourier-smtp",
                name = "smtp",
                log = LogWriter(logger),
            )
            val scope = CoroutineScope(SupervisorJob() + reporter.coroutineHandler)

            scope.launch { error("escaped") }.join()

            logger.entries shouldHaveSize 1
            scope.cancel()
        }
    }
})
