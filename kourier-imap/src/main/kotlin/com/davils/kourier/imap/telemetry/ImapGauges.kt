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

package com.davils.kourier.imap.telemetry

import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meter.Gauge
import com.davils.kourier.imap.ImapMetricNames
import com.davils.kourier.imap.pool.SessionPool
import com.davils.kourier.imap.watch.WatchRegistry

private const val CLIENT: String = "client"
private const val SERVER: String = "server"

internal class ImapGauges(
    private val registry: MeterRegistry,
    private val client: String,
    private val server: String,
) {
    private val activeSessions: Family<Gauge> = gaugeOf(name = ImapMetricNames.SESSIONS_ACTIVE, text = ACTIVE_TEXT)

    private val idleSessions: Family<Gauge> = gaugeOf(name = ImapMetricNames.SESSIONS_IDLE, text = IDLE_TEXT)

    private val activeWatches: Family<Gauge> = gaugeOf(name = ImapMetricNames.WATCHES_ACTIVE, text = WATCHES_TEXT)

    fun sampled(pool: SessionPool, watches: WatchRegistry) {
        gauged(activeSessions, pool.activeSessions)
        gauged(idleSessions, pool.idleSessions)
        gauged(activeWatches, watches.count)
    }

    fun forgotten() {
        listOf(activeSessions, idleSessions, activeWatches).forEach { family -> family.remove(client, server) }
    }

    private fun gaugeOf(name: String, text: String): Family<Gauge> {
        val registration = registry.gauge(name) {
            description = text
            labelKeys(CLIENT, SERVER)
        }
        return registration.family
    }

    private fun gauged(family: Family<Gauge>, value: Int) {
        val gauge = family.with(client, server)
        gauge.set(value.toDouble())
    }

    private companion object {
        const val ACTIVE_TEXT: String = "The IMAP sessions that run an operation."
        const val IDLE_TEXT: String = "The IMAP sessions that wait in the pool."
        const val WATCHES_TEXT: String = "The mailboxes the IMAP client watches."
    }
}
