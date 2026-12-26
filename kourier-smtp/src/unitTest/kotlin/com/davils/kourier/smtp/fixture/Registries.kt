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

package com.davils.kourier.smtp.fixture

import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.name.MetricName
import com.davils.kollect.core.snapshot.FamilySnapshot
import com.davils.kollect.core.snapshot.GaugePoint
import com.davils.kollect.core.snapshot.StateSetPoint
import com.davils.kollect.core.snapshot.SumPoint
import com.davils.kourier.core.lifecycle.MailClientState

internal fun MeterRegistry.counted(name: String, vararg labels: Pair<String, String>): Long {
    val family = find(name).singleOrNull() ?: return 0L
    val points = family.points.filterIsInstance<SumPoint>()
    val matching = points.filter { point ->
        val keys = point.labels.keys.map { key -> key.value }
        labels.all { (key, value) -> point.labels.values.getOrNull(keys.indexOf(key)) == value }
    }
    return matching.sumOf { point -> point.value }.toLong()
}

internal fun MeterRegistry.find(name: String): List<FamilySnapshot> {
    val snapshot = snapshot()
    return listOfNotNull(snapshot.family(MetricName.of(name)))
}

internal fun MeterRegistry.gauged(name: String): Map<String, Double> {
    val points = find(name).flatMap { family -> family.points }
    return points.filterIsInstance<GaugePoint>().associate { point -> point.labels.values.first() to point.value }
}

internal fun MeterRegistry.stateOf(name: String): MailClientState {
    val points = find(name).flatMap { family -> family.points }
    val point = points.filterIsInstance<StateSetPoint>().single()
    return MailClientState.entries[point.active]
}
