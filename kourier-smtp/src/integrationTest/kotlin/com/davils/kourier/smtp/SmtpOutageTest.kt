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

package com.davils.kourier.smtp

import com.davils.kontinuity.circuitbreaker.CallNotPermittedException
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.security.mailTls
import com.davils.kourier.smtp.fixture.SmtpTarget
import com.davils.kourier.smtp.fixture.sending
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpSendResult
import com.davils.kourier.testing.smtp.testMail
import com.davils.kourier.testing.tls.TestTls
import com.davils.krypt.primitive.Crypto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import java.net.ServerSocket

private const val SENDS: Int = 3

private fun closedPort(): Int = ServerSocket(0).use { socket -> socket.localPort }

private fun unreachable(): SmtpTarget = SmtpTarget(
    port = closedPort(),
    security = MailSecurity.StartTls,
    pki = runBlocking { TestTls.create() },
    tls = { _ -> mailTls(Crypto()) },
)

class SmtpOutageTest : FunSpec({
    context("a server that cannot be reached") {
        test("is retried and then cut off by the circuit breaker") {
            val results = sending(unreachable()) { client ->
                List(SENDS) { client.send(testMail()) }
            }

            val failed = results.first().shouldBeInstanceOf<SmtpSendResult.Failed>()
            val refused = results.last().shouldBeInstanceOf<SmtpSendResult.Refused>()
            failed.failure.shouldBeInstanceOf<SmtpFailure.ConnectionFailed>()
            refused.rejection.shouldBeInstanceOf<CallNotPermittedException>()
        }
    }
})
