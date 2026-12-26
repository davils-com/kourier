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

package com.davils.kourier.imap.builder

import com.davils.konnect.core.port.Port
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.validation.violation.Severity
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.imap.ImapViolationCodes
import com.davils.kourier.imap.fixture.TLS
import com.davils.krypt.core.SecretText
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val HOST: String = "imap.example.com"
private const val IMAP: Int = 143
private const val IMAPS: Int = 993
private const val PASSWORD: String = "s3cret"
private const val USER: String = "kourier"
private const val TOO_DEEP: Int = 257
private val unasked: CredentialsProvider = CredentialsProvider { error("asked") }

private fun codesOf(block: ImapClientBuilder.() -> Unit): List<ViolationCode> {
    val builder = ImapClientBuilder()
    builder.block()
    return builder.validate().violations.map { violation -> violation.code }
}

private fun ImapServerBuilder.secured() {
    host = HOST
    tls = TLS
}

private fun portOf(security: MailSecurity): Port {
    val builder = ImapServerBuilder()
    builder.host = HOST
    builder.security = security
    builder.tls = TLS
    return builder.build().port
}

class ImapClientBuilderTest : FunSpec({
    context("a client configuration") {
        test("has sensible defaults") {
            val builder = ImapClientBuilder()
            builder.server { secured() }
            val configuration = builder.build()

            configuration.name shouldBe ImapClientBuilder.DEFAULT_NAME
            configuration.server.port shouldBe Port(IMAPS)
            configuration.server.security shouldBe MailSecurity.Implicit
            configuration.server.tls shouldBe TLS
            configuration.pool.maxSessions shouldBe ImapPoolBuilder.DEFAULT_MAX_SESSIONS
            configuration.pool.validateAfter shouldBe ImapPoolBuilder.DEFAULT_VALIDATE_AFTER
            configuration.timeouts.transfer shouldBe ImapTimeoutsBuilder.DEFAULT_TRANSFER
            configuration.watch.renewAfter shouldBe ImapWatchBuilder.DEFAULT_RENEW_AFTER
            configuration.watch.pollInterval shouldBe ImapWatchBuilder.DEFAULT_POLL_INTERVAL
            configuration.limits.maxMessageSize shouldBe ImapLimitsBuilder.DEFAULT_MAX_MESSAGE_SIZE
            configuration.limits.maxLineLength shouldBe ImapLimitsBuilder.DEFAULT_MAX_LINE_LENGTH
            configuration.credentials shouldBe null
            configuration.resilience shouldBe null
            configuration.events shouldBe null
        }

        test("reports every problem at once") {
            val codes = codesOf {
                name = "imap#1"
                credentials = MailCredentials.Password(" ", SecretText.of(""))
                pool {
                    maxSessions = 0
                    idleTimeout = Duration.ZERO
                }
                timeouts { connect = Duration.INFINITE }
                watch { maxWatches = 0 }
                limits {
                    maxMessageSize = DataSize.ZERO
                    maxDepth = TOO_DEEP
                }
            }

            codes shouldContainExactlyInAnyOrder listOf(
                ImapViolationCodes.INVALID_NAME,
                ViolationCode.REQUIRED,
                ImapViolationCodes.INVALID_CREDENTIALS,
                ImapViolationCodes.INVALID_POOL_SIZE,
                ImapViolationCodes.INVALID_DURATION,
                ImapViolationCodes.INVALID_DURATION,
                ImapViolationCodes.INVALID_LIMIT,
                ImapViolationCodes.INVALID_LIMIT,
                ImapViolationCodes.INVALID_LIMIT,
            )
        }

        test("takes valid nested blocks") {
            val builder = ImapClientBuilder()
            builder.server { secured() }
            builder.timeouts { command = ImapTimeoutsBuilder.DEFAULT_ATTEMPT }
            builder.pool { maxSessions = 1 }
            builder.watch { maxWatches = 1 }
            builder.limits { maxParts = 1 }
            val configuration = builder.build()

            configuration.timeouts.command shouldBe ImapTimeoutsBuilder.DEFAULT_ATTEMPT
            codesOf {
                name = " "
                server { secured() }
            } shouldContainExactly listOf(ImapViolationCodes.INVALID_NAME)
        }

        test("never sends credentials without tls and warns about plaintext") {
            val builder = ImapClientBuilder()
            builder.server {
                host = HOST
                security = MailSecurity.None
            }
            builder.credentials = MailCredentials.Password(USER, SecretText.of(PASSWORD))
            val violations = builder.validate().violations

            violations.map { violation -> violation.code } shouldContainExactly listOf(
                ImapViolationCodes.PLAINTEXT,
                ImapViolationCodes.INSECURE_CREDENTIALS,
            )
            violations.first().severity shouldBe Severity.Warning
        }

        test("takes a provider in place of fixed credentials and never asks it") {
            val builder = ImapClientBuilder()
            builder.server {
                host = HOST
                tls = TLS
            }
            builder.credentialsProvider = unasked
            builder.timeouts { credentials = 1.seconds }
            val configuration = builder.build()

            configuration.credentials shouldBe null
            configuration.credentialsProvider shouldBe builder.credentialsProvider
            configuration.timeouts.credentials shouldBe 1.seconds
            configuration.toString() shouldContain "credentials=provider"
        }

        test("refuses a provider without tls or next to fixed credentials") {
            codesOf {
                server {
                    host = HOST
                    security = MailSecurity.None
                }
                credentialsProvider = unasked
            } shouldContainExactly listOf(ImapViolationCodes.PLAINTEXT, ImapViolationCodes.INSECURE_CREDENTIALS)
            codesOf {
                server {
                    host = HOST
                    tls = TLS
                }
                credentials = MailCredentials.Password(USER, SecretText.of(PASSWORD))
                credentialsProvider = unasked
            } shouldContainExactly listOf(ImapViolationCodes.AMBIGUOUS_CREDENTIALS)
        }

        test("refuses a time limit of the credentials that is not positive") {
            codesOf {
                server {
                    host = HOST
                    tls = TLS
                }
                timeouts { credentials = Duration.ZERO }
            } shouldContainExactly listOf(ImapViolationCodes.INVALID_DURATION)
        }

        test("renders a server without tls") {
            val builder = ImapClientBuilder()
            builder.server {
                host = HOST
                security = MailSecurity.None
            }

            checkNotNull(builder.server).toString() shouldBe "ImapServer($HOST:143, security=None, tls=none)"
        }

        test("requires a host") {
            codesOf { server { tls = TLS } } shouldContainExactly
                listOf(ViolationCode.REQUIRED, ViolationCode.REQUIRED)
        }

        test("refuses a broken host and a secured server without tls") {
            codesOf {
                server { host = "not a host" }
            } shouldContainExactly listOf(
                ImapViolationCodes.INVALID_HOST,
                ImapViolationCodes.MISSING_TLS,
                ViolationCode.REQUIRED,
            )
        }

        test("renders without secrets") {
            val builder = ImapClientBuilder()
            builder.server { secured() }
            builder.credentials = MailCredentials.Password(USER, SecretText.of(PASSWORD))
            val rendered = builder.build().toString()

            rendered shouldContain HOST
            rendered shouldContain "ImapPool("
            rendered shouldContain "ImapTimeouts("
            rendered shouldContain "ImapWatch("
            rendered shouldContain "ImapLimits("
            rendered shouldNotContain PASSWORD
            val anonymous = ImapClientBuilder()
            anonymous.server { secured() }
            anonymous.build().toString() shouldContain "credentials=none"
        }
    }

    context("the default port") {
        test("follows the security") {
            portOf(MailSecurity.Implicit) shouldBe Port(IMAPS)
            portOf(MailSecurity.StartTls) shouldBe Port(IMAP)
            portOf(MailSecurity.None) shouldBe Port(IMAP)
        }
    }
})
