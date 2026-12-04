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

import com.davils.kheck.api.LogLevel
import com.davils.kheck.api.Logger
import com.davils.kheck.api.log
import com.davils.kheck.api.record.LogEventBuilder
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.failure.isolated
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch

/**
 * Writes the records of a Kourier component to a [Logger] of kheck, so that a logger that fails never breaks a
 * mail client: a failure of the logger is contained, counted in [failures] and otherwise ignored.
 *
 * Kourier logs no mail content, no header values and no secrets; credentials appear only as redacted fields. Shared by
 * the Kourier modules; consumers must not use it.
 *
 * @property logger the logger the records go to; [Logger.None] by default, which writes nothing.
 * @since 1.0.0
 */
@DavilsInternal
@OptIn(ExperimentalAtomicApi::class)
public class LogWriter(public val logger: Logger = Logger.None) {
    @PublishedApi
    internal val failed: AtomicLong = AtomicLong(0L)

    /**
     * How often the logger failed.
     *
     * @since 1.0.0
     */
    public val failures: Long get() = failed.load()

    /**
     * Returns a writer for the child logger named [name], or one that writes nothing if the logger fails.
     *
     * @param name the segment of the child logger.
     * @return the writer of the child logger.
     * @since 1.0.0
     */
    public fun child(name: String): LogWriter {
        val child = isolated { logger.child(name) }
        return LogWriter(child.getOrElse { counted() })
    }

    /**
     * Tells whether records at [level] are written.
     *
     * @param level the level.
     * @return true if the logger takes records at [level].
     * @since 1.0.0
     */
    public fun isEnabled(level: LogLevel): Boolean = isolated { logger.isEnabled(level) }.getOrElse { false }

    /**
     * Writes a record at [level] whose fields [event] sets and whose message it returns; [event] runs only if the
     * level is enabled.
     *
     * @param level the level.
     * @param event sets the fields and returns the message, which must be constant text.
     * @since 1.0.0
     */
    public inline fun write(level: LogLevel, crossinline event: LogEventBuilder.() -> String) {
        val written = isolated { logger.log(level) { event() } }
        if (written.isFailure) failed.incrementAndFetch()
    }

    private fun counted(): Logger {
        failed.incrementAndFetch()
        return Logger.None
    }
}
