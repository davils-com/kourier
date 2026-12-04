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

import com.davils.kore.testing.TestClock
import com.davils.kourier.smtp.message.Mail
import com.davils.kourier.smtp.mime.MailRenderer
import com.davils.kourier.smtp.mime.RenderedMail
import com.davils.kourier.testing.smtp.testMail
import kotlin.time.Instant

internal val FIXED_INSTANT: Instant = Instant.parse("2026-11-09T08:30:00Z")

internal const val SEED: Int = 42

internal fun renderer(): MailRenderer = MailRenderer(TestClock(FIXED_INSTANT), SeededEntropy(SEED.toLong()))

internal fun rendered(mail: Mail = testMail()): RenderedMail = renderer().render(mail)
