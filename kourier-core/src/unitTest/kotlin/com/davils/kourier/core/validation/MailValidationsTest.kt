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

package com.davils.kourier.core.validation

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.validate
import com.davils.kore.core.validation.violation.Severity
import com.davils.kore.core.validation.violation.ViolationCode
import com.davils.kourier.core.auth.MailCredentials
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.security.mailTls
import com.davils.krypt.core.SecretText
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest

private val codes = MailViolations(
    invalidHost = ViolationCode("test.invalid-host"),
    missingTls = ViolationCode(MISSING_TLS),
    invalidCredentials = ViolationCode(INVALID_CREDENTIALS),
    insecureCredentials = ViolationCode("test.insecure-credentials"),
)

private const val SUBJECT: String = "test"
private const val USER: String = "kourier"
private const val BROKEN_NAMES: Int = 5
private const val MISSING_TLS: String = "test.missing-tls"
private const val INVALID_CREDENTIALS: String = "test.invalid-credentials"

private const val TARGET: String = ""

private val password: MailCredentials = MailCredentials.Password(USER, SecretText.of("s3cret"))

private fun destroyed(): SecretText {
    val secret = SecretText.of("gone")
    secret.destroy()
    return secret
}

private fun codesOf(block: ValidationScope.() -> Unit): List<String> {
    val validatable = object : Validatable {
        override fun ValidationScope.validate() {
            block()
        }
    }
    val report = validatable.validate(SUBJECT)
    return report.errors.map { violation -> violation.code.value }
}

private fun severitiesOf(block: ValidationScope.() -> Unit): List<Severity> {
    val validatable = object : Validatable {
        override fun ValidationScope.validate() {
            block()
        }
    }
    return validatable.validate(SUBJECT).violations.map { violation -> violation.severity }
}

private fun ValidationScope.credentialsOf(credentials: MailCredentials, security: MailSecurity?) {
    checkCredentials(property = ::TARGET, credentials = credentials, security = security, codes = codes)
}

class MailValidationsTest : FunSpec({
    context("hosts") {
        test("accept a host name") {
            codesOf { checkHost(::TARGET, "mail.example.com", codes) }.shouldBeEmpty()
        }

        test("are required") {
            codesOf { checkHost(::TARGET, null, codes) } shouldContainExactly listOf(ViolationCode.REQUIRED.value)
        }

        test("refuse anything but a host name") {
            codesOf { checkHost(::TARGET, "mail example", codes) } shouldContainExactly listOf("test.invalid-host")
        }
    }

    context("tls") {
        test("is accepted for every kind of security once it is there") {
            runTest {
                val tls = mailTls(Crypto())

                codesOf {
                    checkTls(property = ::TARGET, tls = tls, security = MailSecurity.Implicit, codes = codes)
                    checkTls(property = ::TARGET, tls = tls, security = MailSecurity.None, codes = codes)
                }.shouldBeEmpty()
            }
        }

        test("may be missing for a connection that stays without encryption") {
            codesOf {
                checkTls(property = ::TARGET, tls = null, security = MailSecurity.None, codes = codes)
            }.shouldBeEmpty()
        }

        test("is required for a connection that is secured") {
            codesOf {
                checkTls(property = ::TARGET, tls = null, security = MailSecurity.StartTls, codes = codes)
                checkTls(property = ::TARGET, tls = null, security = MailSecurity.Implicit, codes = codes)
            } shouldContainExactly listOf(MISSING_TLS, MISSING_TLS)
        }
    }

    context("credentials") {
        test("accept a password and a token over tls") {
            codesOf {
                credentialsOf(password, MailSecurity.StartTls)
                credentialsOf(MailCredentials.OAuth2(USER) { SecretText.of("t") }, null)
            }.shouldBeEmpty()
        }

        test("refuse a broken user name or a blank password") {
            codesOf {
                credentialsOf(MailCredentials.Password(" ", SecretText.of("p")), null)
                credentialsOf(MailCredentials.Password("a\r\nb", SecretText.of("p")), null)
                credentialsOf(MailCredentials.Password(USER, SecretText.of(" ")), null)
                credentialsOf(MailCredentials.Password(USER, destroyed()), null)
                credentialsOf(MailCredentials.OAuth2("a\nb") { SecretText.of("t") }, null)
            } shouldContainExactly List(BROKEN_NAMES) { INVALID_CREDENTIALS }
        }

        test("are never sent without tls") {
            codesOf { credentialsOf(password, MailSecurity.None) } shouldContainExactly
                listOf("test.insecure-credentials")
            severitiesOf { credentialsOf(password, MailSecurity.None) } shouldBe
                listOf(Severity.Error)
        }
    }
})
