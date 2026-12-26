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

package com.davils.kourier.smtp.pool.fixture

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.smtp.builder.SmtpPool
import com.davils.kourier.smtp.builder.SmtpPoolBuilder
import com.davils.kourier.smtp.fixture.FakeSmtpServer
import com.davils.kourier.smtp.fixture.openerOf
import com.davils.kourier.smtp.pool.SessionPool
import kotlin.time.TestTimeSource

internal class PoolSetup(block: SmtpPoolBuilder.() -> Unit = {}) {
    val server = FakeSmtpServer()

    val listener = RecordingPoolListener()

    val time = TestTimeSource()

    val pool = SessionPool(
        settings = settingsOf(block),
        opener = openerOf(server)::open,
        timeSource = time,
        listener = listener,
    )

    fun quits(): Int = server.commands.count { command -> command == "QUIT" }

    private fun settingsOf(block: SmtpPoolBuilder.() -> Unit): SmtpPool {
        val builder = SmtpPoolBuilder()
        builder.block()
        return builder.build()
    }
}
