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

package com.davils.kourier.core.lifecycle

import com.davils.kore.core.annotation.DavilsInternal
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class AdmissionTest : FunSpec({
    context("admission") {
        test("lets mails in while it is open") {
            val admission = Admission()

            admission.enter() shouldBe true
            admission.leave()
            admission.awaitIdle(1.seconds) shouldBe true
        }

        test("waits for mails in flight no longer than its timeout") {
            val admission = Admission()

            admission.enter() shouldBe true
            admission.awaitIdle(10.milliseconds) shouldBe false
        }

        test("drains once and then refuses mails") {
            val admission = Admission()

            admission.drain() shouldBe true
            admission.drain() shouldBe false
            admission.enter() shouldBe false
            admission.state.value shouldBe MailClientState.Draining
        }

        test("closes once") {
            val admission = Admission()

            admission.close() shouldBe true
            admission.close() shouldBe false
            admission.drain() shouldBe false
        }
    }
})
