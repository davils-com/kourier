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

package com.davils.kourier.core.auth

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.krypt.core.SecretText
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

class MailCredentialsTest : FunSpec({
    context("rendering") {
        test("never shows a password") {
            MailCredentials.Password("kourier", SecretText.of("s3cret")).toString() shouldNotContain "s3cret"
        }

        test("never shows a token") {
            val credentials = MailCredentials.OAuth2("kourier") { SecretText.of("t0ken") }

            credentials.toString() shouldBe "OAuth2(username=kourier, token=****)"
            credentials.token().revealText() shouldBe "t0ken"
        }
    }
})
