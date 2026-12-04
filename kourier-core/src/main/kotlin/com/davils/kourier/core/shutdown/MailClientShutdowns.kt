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

package com.davils.kourier.core.shutdown

import com.davils.knot.shutdown.Shutdown
import com.davils.knot.shutdown.ShutdownPlanBuilder
import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.kourier.core.lifecycle.MailClient
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val DRAIN_SUFFIX: String = "-drain"
private const val CLOSE_SUFFIX: String = "-close"
private val DEFAULT_DRAIN_TIMEOUT: Duration = 30.seconds
private val DRAIN_MARGIN: Duration = 1.seconds

/**
 * Adds [client] to the shutdown plan: it is drained in [com.davils.knot.shutdown.ShutdownPhase.Drain] by the task
 * `<name>-drain` and closed in [com.davils.knot.shutdown.ShutdownPhase.Release] by the task `<name>-close`.
 *
 * The drain waits at most [drainTimeout] and never longer than the time the shutdown has left, less one second, so
 * the close still runs in time.
 *
 * @param client the client.
 * @param drainTimeout how long the operations in flight may take; 30 seconds by default.
 * @param name the prefix of the task names; the name of the client by default.
 * @since 1.0.0
 */
public fun ShutdownPlanBuilder<*>.mailClient(
    client: MailClient,
    drainTimeout: Duration = DEFAULT_DRAIN_TIMEOUT,
    name: String = client.name,
) {
    drain {
        task(name + DRAIN_SUFFIX) {
            timeout = drainTimeout + DRAIN_MARGIN
            action { client.drain(minOf(a = drainTimeout, b = remaining - DRAIN_MARGIN)) }
        }
    }
    release {
        task(name + CLOSE_SUFFIX) { action { client.close() } }
    }
}

/**
 * Registers [client] with a running shutdown, as [mailClient] does in a plan.
 *
 * @param client the client.
 * @param drainTimeout how long the operations in flight may take; 30 seconds by default.
 * @param name the prefix of the task names; the name of the client by default.
 * @return the registration, which is refused once the shutdown has started.
 * @since 1.0.0
 */
public fun Shutdown.adopt(
    client: MailClient,
    drainTimeout: Duration = DEFAULT_DRAIN_TIMEOUT,
    name: String = client.name,
): ShutdownRegistration = register { mailClient(client = client, drainTimeout = drainTimeout, name = name) }
