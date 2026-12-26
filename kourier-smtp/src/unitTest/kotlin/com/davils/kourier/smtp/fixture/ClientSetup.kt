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

package com.davils.kourier.smtp.fixture

import com.davils.kollect.core.meterRegistry
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.testing.TestClock
import com.davils.kourier.core.auth.CredentialsSource
import com.davils.kourier.smtp.builder.SmtpClientBuilder
import com.davils.kourier.smtp.builder.SmtpClientConfiguration
import com.davils.kourier.smtp.resilience.DefaultResilience
import com.davils.kourier.smtp.runtime.PooledSmtpClient
import com.davils.kourier.smtp.session.SessionOpening
import io.kotest.core.test.TestScope
import io.kotest.engine.coroutines.backgroundScope
import io.kotest.engine.coroutines.testScheduler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

internal class ClientSetup(
    scope: TestScope,
    opening: (suspend (suspend () -> SessionOpening) -> SessionOpening)? = null,
    block: SmtpClientBuilder.() -> Unit = {},
) {
    val server = FakeSmtpServer()

    val registry = meterRegistry()

    val configuration: SmtpClientConfiguration = configurationOf(scope, block)

    private val opener = openerOf(
        server = server,
        source = CredentialsSource.ofOrNull(
            credentials = configuration.credentials,
            provider = configuration.credentialsProvider,
            timeout = configuration.timeouts.credentials,
        ),
    )

    val client = PooledSmtpClient(
        configuration = configuration,
        resilience = configuration.resilience ?: DefaultResilience.of(configuration),
        scope = scope.backgroundScope,
        opener = { opening?.invoke(opener::open) ?: opener.open() },
    )

    fun quits(): Int = server.commands.count { command -> command == "QUIT" }

    private fun configurationOf(scope: TestScope, block: SmtpClientBuilder.() -> Unit): SmtpClientConfiguration {
        val builder = SmtpClientBuilder()
        builder.server {
            host = HOST
            tls = TLS
        }
        builder.credentials = CREDENTIALS
        builder.meters = registry
        builder.timeSource = scope.testScheduler.timeSource
        builder.dispatcher = unconfined()
        builder.clock = TestClock(FIXED_INSTANT)
        builder.entropy = SeededEntropy(SEED.toLong())
        builder.block()
        return builder.build()
    }
}

@Suppress("InjectDispatcher")
private fun unconfined(): CoroutineDispatcher = Dispatchers.Unconfined
