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

package com.davils.kourier.core.transport

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.security.MailSecurity
import com.davils.kourier.core.transport.channel.ChannelOpener
import com.davils.kourier.core.transport.channel.NioChannelOpener
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlin.time.Duration

/**
 * Opens TCP connections to one mail server, with asynchronous sockets of the JDK and TLS through an
 * [javax.net.ssl.SSLEngine] of the [MailEndpoint.tls] context, so no thread ever waits for the network.
 *
 * Only the lookup of the host name blocks, because the JDK has no asynchronous resolver; it runs on a view of
 * [Dispatchers.IO] limited to four threads. The delegated tasks of the TLS handshake run on [tasks]. Shared by the
 * Kourier modules; consumers must not use it.
 *
 * @since 1.0.0
 */
@DavilsInternal
public class SocketTransport internal constructor(
    private val endpoint: MailEndpoint,
    private val connectTimeout: Duration,
    private val tasks: CoroutineDispatcher,
    private val opener: ChannelOpener,
) : MailTransport {
    /**
     * Creates a transport to [endpoint].
     *
     * @param endpoint where to connect and how to protect the connection.
     * @param connectTimeout how long connecting and the TLS handshake may take each.
     * @param tasks where the CPU bound delegated tasks of the TLS handshake run.
     * @since 1.0.0
     */
    public constructor(
        endpoint: MailEndpoint,
        connectTimeout: Duration,
        tasks: CoroutineDispatcher = Dispatchers.Default,
    ) : this(endpoint, connectTimeout, tasks, NioChannelOpener(resolver))

    /**
     * Connects and, for implicit TLS, completes the handshake.
     *
     * @return the connection.
     * @throws java.io.IOException if the server cannot be reached in time or the handshake fails.
     * @since 1.0.0
     */
    override suspend fun connect(): MailConnection {
        val channel = opener.open(endpoint.host, endpoint.port, connectTimeout)
        val connection = ChannelConnection(
            channel = channel,
            endpoint = endpoint,
            handshakeTimeout = connectTimeout,
            tasks = tasks,
        )
        var isReady = false
        try {
            if (endpoint.security == MailSecurity.Implicit) connection.upgradeToTls()
            isReady = true
        } finally {
            if (!isReady) connection.close()
        }
        return connection
    }

    /**
     * Renders the endpoint.
     *
     * @return the rendered transport.
     * @since 1.0.0
     */
    override fun toString(): String = "SocketTransport($endpoint)"

    private companion object {
        private const val RESOLVER_THREADS: Int = 4

        @Suppress("InjectDispatcher")
        private val resolver: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(RESOLVER_THREADS)
    }
}
