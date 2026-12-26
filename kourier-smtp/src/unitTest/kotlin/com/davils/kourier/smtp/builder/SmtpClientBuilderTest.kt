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

import com.davils.konnect.core.port.Port
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.core.validation.violation.Severity
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kourier.core.auth.CredentialsProvider
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.smtp.SmtpViolationCodes
import com.davils.kourier.smtp.fixture.TLS
import com.davils.krypt.core.SecretText
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val USER: String = "kourier"
private const val SUBMISSION: Int = 587
private const val CUSTOM_PORT: Int = 2525

private fun clientCodes(block: SmtpClientBuilder.() -> Unit): List<ViolationCode> {
    val builder = SmtpClientBuilder()
    builder.block()
    return builder.validate().violations.map { violation -> violation.code }
}

private fun serverCodes(block: SmtpServerBuilder.() -> Unit): List<ViolationCode> {
    val builder = SmtpServerBuilder()
    builder.block()
    return builder.validate().violations.map { violation -> violation.code }
}

private const val HOST: String = "mail.example.com"
private const val PASSWORD: String = "s3cret"
private val unasked: CredentialsProvider = CredentialsProvider { error("asked") }

class SmtpClientBuilderTest : FunSpec({
    context("a client configuration") {
        test("has sensible defaults") {
            val builder = SmtpClientBuilder()
            builder.server {
                host = HOST
                tls = TLS
            }
            val configuration = builder.build()

            configuration.name shouldBe SmtpClientBuilder.DEFAULT_NAME
            configuration.server.port shouldBe Port(SUBMISSION)
            configuration.server.security shouldBe MailSecurity.StartTls
            configuration.server.tls shouldBe TLS
            configuration.pool.maxSessions shouldBe SmtpPoolBuilder.DEFAULT_MAX_SESSIONS
            configuration.timeouts.command shouldBe SmtpTimeoutsBuilder.DEFAULT_COMMAND
            configuration.credentials shouldBe null
            configuration.resilience shouldBe null
        }

        test("reports every problem at once") {
            val codes = clientCodes {
                name = "smtp#1"
                credentials = MailCredentials.Password(" ", SecretText.of(""))
                pool {
                    maxSessions = 0
                    maxMessagesPerSession = 0
                    idleTimeout = Duration.ZERO
                }
                timeouts { connect = Duration.INFINITE }
            }

            codes shouldContainExactlyInAnyOrder listOf(
                SmtpViolationCodes.INVALID_NAME,
                ViolationCode.REQUIRED,
                SmtpViolationCodes.INVALID_CREDENTIALS,
                SmtpViolationCodes.INVALID_POOL_SIZE,
                SmtpViolationCodes.INVALID_MESSAGES_PER_SESSION,
                SmtpViolationCodes.INVALID_DURATION,
                SmtpViolationCodes.INVALID_DURATION,
            )
        }

        test("keeps the server, the pool and the timeouts it can use") {
            val builder = SmtpClientBuilder()
            builder.name = " "
            builder.server {
                port = Port(CUSTOM_PORT)
                tls = TLS
            }
            builder.timeouts { command = 5.seconds }
            builder.pool { maxSessions = 2 }

            builder.validate().violations.map { violation -> violation.code } shouldContainExactlyInAnyOrder listOf(
                ViolationCode.REQUIRED,
                ViolationCode.REQUIRED,
                SmtpViolationCodes.INVALID_NAME,
            )
            builder.timeouts.command shouldBe 5.seconds
            builder.pool.maxSessions shouldBe 2
        }

        test("never sends credentials without tls") {
            clientCodes {
                server {
                    host = HOST
                    security = MailSecurity.None
                }
                credentials = MailCredentials.OAuth2(USER) { SecretText.of("token") }
            } shouldContainExactly listOf(SmtpViolationCodes.PLAINTEXT, SmtpViolationCodes.INSECURE_CREDENTIALS)
        }

        test("accepts usable credentials") {
            clientCodes {
                server {
                    host = HOST
                    tls = TLS
                }
                credentials = MailCredentials.Password(USER, SecretText.of(PASSWORD))
            }.shouldBeEmpty()
        }

        test("takes a provider in place of fixed credentials and never asks it") {
            val builder = SmtpClientBuilder()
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
            clientCodes {
                server {
                    host = HOST
                    security = MailSecurity.None
                }
                credentialsProvider = unasked
            } shouldContainExactly listOf(SmtpViolationCodes.PLAINTEXT, SmtpViolationCodes.INSECURE_CREDENTIALS)
            clientCodes {
                server {
                    host = HOST
                    tls = TLS
                }
                credentials = MailCredentials.Password(USER, SecretText.of(PASSWORD))
                credentialsProvider = unasked
            } shouldContainExactly listOf(SmtpViolationCodes.AMBIGUOUS_CREDENTIALS)
        }

        test("refuses a time limit of the credentials that is not positive") {
            clientCodes {
                server {
                    host = HOST
                    tls = TLS
                }
                timeouts { credentials = Duration.ZERO }
            } shouldContainExactly listOf(SmtpViolationCodes.INVALID_DURATION)
        }

        test("without a server cannot be used") {
            shouldThrow<IllegalStateException> { SmtpClientConfiguration(SmtpClientBuilder()).server }
            shouldThrow<ValidationException> { SmtpClientBuilder().build() }
        }

        test("renders without secrets") {
            val builder = SmtpClientBuilder()
            builder.server {
                host = HOST
                tls = TLS
            }
            builder.credentials = MailCredentials.Password(USER, SecretText.of(PASSWORD))
            val rendered = builder.build().toString()

            rendered shouldNotContain PASSWORD
            SmtpClientConfiguration(SmtpClientBuilder()).toString() shouldBe
                "SmtpClientConfiguration(name=smtp, server=none, credentials=none, " +
                "pool=${SmtpPoolBuilder().build()}, timeouts=${SmtpTimeoutsBuilder().build()})"
        }
    }

    context("a server configuration") {
        test("takes an explicit port, an ip address and a pinned certificate") {
            val builder = SmtpServerBuilder()
            builder.host = "[192.0.2.1]"
            builder.port = Port(CUSTOM_PORT)
            builder.security = MailSecurity.Implicit
            builder.tls = TLS
            builder.heloName = "kourier.example.com"
            val server = builder.build()

            server.port shouldBe Port(CUSTOM_PORT)
            server.toString() shouldBe "SmtpServer([192.0.2.1]:$CUSTOM_PORT, security=Implicit, " +
                "tls=configured, heloName=kourier.example.com)"
        }

        test("is secured with the tls it was given") {
            serverCodes {
                host = HOST
                tls = TLS
            }.shouldBeEmpty()
        }

        test("reports every problem at once") {
            serverCodes {
                host = "not a host"
                heloName = "not a name"
            } shouldContainExactlyInAnyOrder listOf(
                SmtpViolationCodes.INVALID_HOST,
                SmtpViolationCodes.INVALID_HELO_NAME,
                SmtpViolationCodes.MISSING_TLS,
            )
        }

        test("needs its tls unless it stays without encryption") {
            serverCodes { host = HOST } shouldContainExactly listOf(SmtpViolationCodes.MISSING_TLS)
            serverCodes {
                host = HOST
                security = MailSecurity.Implicit
            } shouldContainExactly listOf(SmtpViolationCodes.MISSING_TLS)
        }

        test("warns about plaintext and needs a host") {
            val builder = SmtpServerBuilder()
            builder.security = MailSecurity.None
            val report = builder.validate()

            report.violations.map { violation -> violation.severity } shouldContainExactlyInAnyOrder
                listOf(Severity.Error, Severity.Warning)
            SmtpServer(builder).toString() shouldBe
                "SmtpServer(none:25, security=None, tls=none, heloName=localhost)"
            shouldThrow<IllegalStateException> { SmtpServer(builder).host }
        }
    }

    context("timeouts and pools") {
        test("render their settings") {
            val timeouts = SmtpTimeoutsBuilder()
            timeouts.attempt = 1.seconds
            val pool = SmtpPoolBuilder().build()

            timeouts.build().toString() shouldBe "SmtpTimeouts(connect=10s, command=1m, data=10m, attempt=1s, " +
                "credentials=10s)"
            pool.toString() shouldBe
                "SmtpPool(maxSessions=4, maxMessagesPerSession=100, " +
                "idleTimeout=30s, maxLifetime=10m, validateAfter=5s)"
        }
    }
})
