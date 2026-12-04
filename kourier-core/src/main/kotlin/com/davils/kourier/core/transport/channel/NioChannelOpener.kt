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

package com.davils.kourier.core.transport.channel

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.annotation.DavilsPlatformBinding
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.nio.channels.AsynchronousSocketChannel
import kotlin.time.Duration

@DavilsPlatformBinding
internal class NioChannelOpener(private val resolver: CoroutineDispatcher) : ChannelOpener {
    override suspend fun open(host: String, port: Int, timeout: Duration): ByteChannel {
        val connected = withTimeoutOrNull(timeout) { connected(host, port) }
        return connected ?: throw SocketTimeoutException("The connection to the server timed out")
    }

    private suspend fun connected(host: String, port: Int): ByteChannel {
        val addresses = withContext(
            resolver,
        ) { InetAddress.getAllByName(host.removeSurrounding(prefix = "[", suffix = "]")) }
        var last: IOException? = null
        for (address in addresses) {
            val channel = NioChannel(AsynchronousSocketChannel.open())
            try {
                channel.connect(InetSocketAddress(address, port))
                return channel
            } catch (failure: IOException) {
                channel.close()
                last = failure
            }
        }
        throw last ?: IOException("The host of the server has no address")
    }
}
