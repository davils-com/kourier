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

package com.davils.kourier.imap.auth

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.auth.revealText
import com.davils.kourier.imap.fixture.resultOf
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.Capabilities
import com.davils.krypt.core.SecretText
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.io.encoding.Base64

private const val USER: String = "kourier"
private const val SECRET: String = "s3cret"
private const val PLAIN: String = "AUTH=PLAIN"

private val password: MailCredentials = MailCredentials.Password(USER, SecretText.of(SECRET))
private val oauth: MailCredentials = MailCredentials.OAuth2(USER) { SecretText.of("t0ken") }

private fun offered(vararg names: String): Capabilities = Capabilities.of(names.toList())

private fun decoded(secret: SecretText): String = Base64.decode(secret.revealText()).decodeToString()

private suspend fun saslOf(credentials: MailCredentials, vararg names: String): AuthPlan.Sasl =
    checkNotNull(AuthPlans.of(credentials, offered(*names))) as AuthPlan.Sasl

class AuthPlansTest : FunSpec({
    context("passwords") {
        test("prefer plain with an initial response") {
            val plan = saslOf(password, PLAIN, "AUTH=LOGIN", "SASL-IR")

            plan.mechanism shouldBe "PLAIN"
            decoded(checkNotNull(plan.initial)) shouldBe "\u0000$USER\u0000$SECRET"
            plan.answers shouldBe emptyList()
        }

        test("answer plain after a challenge without sasl-ir") {
            val plan = AuthPlans.of(password, offered(PLAIN)).shouldBeInstanceOf<AuthPlan.Sasl>()

            plan.initial.shouldBeNull()
            decoded(plan.answers.single()) shouldBe "\u0000$USER\u0000$SECRET"
        }

        test("fall back to sasl login and the login command") {
            val login = AuthPlans.of(password, offered("AUTH=LOGIN")).shouldBeInstanceOf<AuthPlan.Sasl>()
            val command = AuthPlans.of(password, offered()).shouldBeInstanceOf<AuthPlan.Login>()

            login.answers.map(::decoded) shouldBe listOf(USER, SECRET)
            command.user shouldBe USER
            command.password.revealText() shouldBe SECRET
            AuthPlans.of(password, offered("LOGINDISABLED")).shouldBeNull()
        }
    }

    context("tokens") {
        test("use xoauth2 when it is offered") {
            val plan = AuthPlans.of(oauth, offered("AUTH=XOAUTH2", "SASL-IR")).shouldBeInstanceOf<AuthPlan.Sasl>()

            plan.mechanism shouldBe "XOAUTH2"
            decoded(checkNotNull(plan.initial)) shouldBe "user=kourier\u0001auth=Bearer t0ken\u0001\u0001"
            AuthPlans.of(oauth, offered(PLAIN)).shouldBeNull()
        }
    }

    context("outcomes") {
        test("carry the capabilities of the code or the responses") {
            val withCode = AuthPlans.outcomeOf(resultOf(completion = "K1 OK [CAPABILITY IMAP4rev1 IDLE] in"))
            val withData = AuthPlans.outcomeOf(resultOf("* CAPABILITY IMAP4rev1 MOVE"))
            val without = AuthPlans.outcomeOf(resultOf())

            withCode.shouldBeInstanceOf<AuthOutcome.Authenticated>().capabilities?.isIdleOffered shouldBe true
            withData.shouldBeInstanceOf<AuthOutcome.Authenticated>().capabilities?.isMoveOffered shouldBe true
            without.shouldBeInstanceOf<AuthOutcome.Authenticated>().capabilities.shouldBeNull()
        }

        test("report a refused login") {
            val refused = AuthPlans.outcomeOf(resultOf(completion = "K1 NO [AUTHENTICATIONFAILED] wrong"))

            refused
                .shouldBeInstanceOf<AuthOutcome.Failed>()
                .failure
                .shouldBeInstanceOf<ImapFailure.AuthenticationFailed>()
        }
    }
})
