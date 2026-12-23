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
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.SocketAddress
import java.nio.ByteBuffer
import java.nio.channels.AsynchronousSocketChannel
import java.nio.channels.CompletionHandler
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@DavilsPlatformBinding
@Suppress("ForbiddenVoid")
internal class NioChannel(private val channel: AsynchronousSocketChannel) : ByteChannel {
    override val isSecure: Boolean get() = false

    suspend fun connect(address: SocketAddress) {
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { close() }
            channel.connect(address, continuation, VoidHandler)
        }
    }

    override suspend fun read(target: ByteBuffer): Int = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { close() }
        channel.read(target, continuation, CountHandler)
    }

    override suspend fun write(source: ByteBuffer) {
        while (source.hasRemaining()) {
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { close() }
                channel.write(source, continuation, CountHandler)
            }
        }
    }

    override fun close() {
        val _ = runCatching { channel.close() }
    }

    private object CountHandler : CompletionHandler<Int, CancellableContinuation<Int>> {
        override fun completed(result: Int, attachment: CancellableContinuation<Int>) {
            attachment.resume(result)
        }

        override fun failed(exc: Throwable, attachment: CancellableContinuation<Int>) {
            attachment.resumeWithException(exc)
        }
    }

    private object VoidHandler : CompletionHandler<Void?, CancellableContinuation<Unit>> {
        override fun completed(result: Void?, attachment: CancellableContinuation<Unit>) {
            attachment.resume(Unit)
        }

        override fun failed(exc: Throwable, attachment: CancellableContinuation<Unit>) {
            attachment.resumeWithException(exc)
        }
    }
}
