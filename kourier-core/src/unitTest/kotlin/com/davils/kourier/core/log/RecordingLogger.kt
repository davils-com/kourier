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

package com.davils.kourier.core.log

import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.LoggerName
import com.davils.kore.kheck.record.LogEvent
import java.util.concurrent.CopyOnWriteArrayList

internal class RecordingLogger private constructor(
    override val name: LoggerName,
    private val threshold: LogLevel,
    private val journal: CopyOnWriteArrayList<LoggedEvent>,
) : Logger {
    val entries: List<LoggedEvent> get() = journal.toList()

    val messages: List<String> get() = entries.map { entry -> entry.event.message }

    constructor(threshold: LogLevel = LogLevel.Trace) : this(LoggerName.ROOT, threshold, CopyOnWriteArrayList())

    override fun isEnabled(level: LogLevel): Boolean = level.isAtLeast(threshold)

    override fun emit(level: LogLevel, event: LogEvent) {
        if (!isEnabled(level)) return
        journal += LoggedEvent(level = level, event = event, logger = name)
    }

    override fun child(name: String): Logger = RecordingLogger(this.name.child(name), threshold, journal)

    class LoggedEvent(val level: LogLevel, val event: LogEvent, val logger: LoggerName)
}
