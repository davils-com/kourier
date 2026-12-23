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

package com.davils.kourier.core.transport.tls.fixture

import com.davils.kourier.core.transport.channel.ByteChannel
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

internal class MemoryChannel(input: ByteArray = ByteArray(0)) : ByteChannel {
    private val pending: ByteBuffer = ByteBuffer.wrap(input)

    private val output = ByteArrayOutputStream()

    var isClosed: Boolean = false

    val written: ByteArray get() = output.toByteArray()

    override val isSecure: Boolean get() = false

    override suspend fun read(target: ByteBuffer): Int {
        if (!pending.hasRemaining()) return END_OF_STREAM
        val count = minOf(a = pending.remaining(), b = target.remaining())
        val slice = pending.slice(pending.position(), count)
        target.put(slice)
        pending.position(pending.position() + count)
        return count
    }

    override suspend fun write(source: ByteBuffer) {
        val bytes = ByteArray(source.remaining())
        source.get(bytes)
        output.writeBytes(bytes)
    }

    override fun close() {
        isClosed = true
    }

    private companion object {
        private const val END_OF_STREAM: Int = -1
    }
}
