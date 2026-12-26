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

package com.davils.kourier.smtp.telemetry

import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meter.Gauge
import com.davils.kourier.smtp.SmtpMetricNames
import com.davils.kourier.smtp.pool.SessionPool

private const val CLIENT: String = "client"
private const val SERVER: String = "server"

internal class SmtpGauges(
    private val registry: MeterRegistry,
    private val client: String,
    private val server: String,
) {
    private val activeSessions: Family<Gauge> = gaugeOf(name = SmtpMetricNames.SESSIONS_ACTIVE, text = ACTIVE_TEXT)

    private val idleSessions: Family<Gauge> = gaugeOf(name = SmtpMetricNames.SESSIONS_IDLE, text = IDLE_TEXT)

    fun sampled(pool: SessionPool) {
        gauged(activeSessions, pool.activeSessions)
        gauged(idleSessions, pool.idleSessions)
    }

    fun forgotten() {
        listOf(activeSessions, idleSessions).forEach { family -> family.remove(client, server) }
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
        const val ACTIVE_TEXT: String = "The SMTP sessions that are delivering a mail."
        const val IDLE_TEXT: String = "The SMTP sessions that wait in the pool."
    }
}
