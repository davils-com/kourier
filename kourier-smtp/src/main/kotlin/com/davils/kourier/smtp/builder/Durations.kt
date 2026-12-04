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

package com.davils.kourier.smtp.builder

import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kourier.smtp.SmtpViolationCodes
import kotlin.reflect.KProperty
import kotlin.time.Duration

internal fun ValidationScope.checkDuration(property: KProperty<*>, duration: Duration) {
    if (duration.isPositive() && duration.isFinite()) return
    fail(property, "must be positive and finite, but was $duration", SmtpViolationCodes.INVALID_DURATION)
}

internal fun ValidationScope.checkAtLeastOne(property: KProperty<*>, value: Int, code: ViolationCode) {
    if (value >= 1) return
    fail(property, "must be at least 1, but was $value", code)
}
