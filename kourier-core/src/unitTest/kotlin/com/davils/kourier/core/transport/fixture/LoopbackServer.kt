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

package com.davils.kourier.core.transport.fixture

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import javax.net.ServerSocketFactory
import kotlin.concurrent.thread

internal class LoopbackServer(
    factory: ServerSocketFactory = ServerSocketFactory.getDefault(),
    private val handler: (Socket) -> Unit,
) : AutoCloseable {
    private val server: ServerSocket = factory.createServerSocket(0, BACKLOG, InetAddress.getLoopbackAddress())

    private val failures = CopyOnWriteArrayList<Throwable>()

    val port: Int get() = server.localPort

    val errors: List<Throwable> get() = failures.toList()

    init {
        thread(isDaemon = true, name = "loopback-accept") { accepting() }
    }

    override fun close() {
        server.close()
    }

    private fun accepting() {
        while (!server.isClosed) {
            val socket = runCatching { server.accept() }.getOrNull() ?: return
            thread(isDaemon = true, name = "loopback-client") { served(socket) }
        }
    }

    private fun served(socket: Socket) {
        socket.use { client -> runCatching { handler(client) }.onFailure { failure -> failures += failure } }
    }

    private companion object {
        private const val BACKLOG: Int = 64
    }
}
