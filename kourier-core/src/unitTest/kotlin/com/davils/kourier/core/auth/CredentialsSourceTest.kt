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
import com.davils.kore.core.outcome.Outcome
import com.davils.krypt.core.SecretText
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.yield
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val USER: String = "kourier"
private const val SECRET: String = "s3cret"
private const val UNUSABLE: Int = 5
private val limit: Duration = 10.seconds

private fun passwordOf(text: String, user: String = USER): MailCredentials.Password =
    MailCredentials.Password(user, SecretText.of(text))

private fun destroyed(): SecretText {
    val secret = SecretText.of(SECRET)
    secret.destroy()
    return secret
}

private suspend fun textOf(credentials: MailCredentials): String = when (credentials) {
    is MailCredentials.Password -> credentials.password.revealText()
    is MailCredentials.OAuth2 -> credentials.token().revealText()
}

private suspend fun lentBy(provider: CredentialsProvider): Outcome<String, CredentialsFailure> =
    CredentialsSource(provider, limit).lend { credentials -> "${credentials.username} ${textOf(credentials)}" }

class CredentialsSourceTest : FunSpec({
    context("lending").config(coroutineTestScope = true) {
        test("asks the provider every time, so a rotated secret is used next") {
            val secrets = ArrayDeque(listOf("old", "new"))
            val source = CredentialsSource({ passwordOf(secrets.removeFirst()) }, limit)

            List(2) { source.lend(::textOf) } shouldContainExactly
                listOf(Outcome.Success("old"), Outcome.Success("new"))
        }

        test("hands out the token of oauth") {
            lentBy { MailCredentials.OAuth2(USER) { SecretText.of("t0ken") } } shouldBe
                Outcome.Success("$USER t0ken")
        }

        test("lends a copy that is wiped afterwards and leaves the secret to its owner") {
            val owned = passwordOf(SECRET)
            val source = CredentialsSource(CredentialsProvider.of(owned), limit)

            val lent = source.lend { credentials ->
                val copy = (credentials as MailCredentials.Password).password
                owned.password.destroy()
                copy.revealText() shouldBe SECRET
                copy
            }

            lent.shouldBeInstanceOf<Outcome.Success<SecretText>>().value.isDestroyed shouldBe true
        }

        test("throws on what the authentication throws and wipes the copy") {
            val source = CredentialsSource(CredentialsProvider.of(passwordOf(SECRET)), limit)
            val copies = mutableListOf<SecretText>()

            shouldThrow<IOException> {
                source.lend { credentials ->
                    copies += (credentials as MailCredentials.Password).password
                    throw IOException("reset")
                }
            }

            copies.single().isDestroyed shouldBe true
        }
    }

    context("a provider that fails").config(coroutineTestScope = true) {
        test("is contained with a reason that quotes nothing") {
            val refused = Outcome.Failure(CredentialsFailure.Unavailable)

            lentBy { error("vault said $SECRET") } shouldBe refused
            lentBy { throw NotImplementedError(SECRET) } shouldBe refused
            lentBy { MailCredentials.OAuth2(USER) { error("vault said $SECRET") } } shouldBe refused
            CredentialsFailure.entries.forEach { failure -> failure.reason shouldNotContain SECRET }
        }

        test("never cancels its caller with a cancellation of its own") {
            lentBy { throw CancellationException("foreign") } shouldBe
                Outcome.Failure(CredentialsFailure.Unavailable)
        }

        test("is given up after the time limit") {
            lentBy { awaitCancellation() } shouldBe Outcome.Failure(CredentialsFailure.TimedOut)
            lentBy { MailCredentials.OAuth2(USER) { awaitCancellation() } } shouldBe
                Outcome.Failure(CredentialsFailure.TimedOut)
        }

        test("hands out credentials that cannot be used") {
            val unusable = listOf(
                passwordOf(SECRET, user = " "),
                passwordOf(SECRET, user = "a\r\nb"),
                passwordOf(" "),
                MailCredentials.Password(USER, destroyed()),
                MailCredentials.OAuth2(USER) { SecretText.of("") },
            )

            unusable.map { credentials -> lentBy(CredentialsProvider.of(credentials)) } shouldContainExactly
                List(UNUSABLE) { Outcome.Failure(CredentialsFailure.Unusable) }
        }
    }

    context("a caller that is cancelled").config(coroutineTestScope = true) {
        test("stops waiting for the provider") {
            coroutineScope {
                val asking = async { lentBy { awaitCancellation() } }
                yield()

                asking.cancelAndJoin()

                asking.isCancelled shouldBe true
            }
        }
    }

    context("the source of a configuration") {
        test("prefers the provider and is absent without credentials") {
            val fixed = passwordOf("fixed")
            val provided = CredentialsSource.ofOrNull(fixed, { passwordOf("provided") }, limit)
            val constant = CredentialsSource.ofOrNull(fixed, provider = null, timeout = limit)

            provided.shouldNotBeNull().lend(::textOf) shouldBe Outcome.Success("provided")
            constant.shouldNotBeNull().lend(::textOf) shouldBe Outcome.Success("fixed")
            CredentialsSource.ofOrNull(credentials = null, provider = null, timeout = limit).shouldBeNull()
        }
    }
})
