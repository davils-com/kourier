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

package com.davils.kourier.core.transport.channel

import java.io.IOException
import java.nio.ByteBuffer

internal object ClosedChannel : ByteChannel {
    override val isSecure: Boolean get() = false

    override suspend fun read(target: ByteBuffer): Int = closed()

    override suspend fun write(source: ByteBuffer): Unit = closed()

    override fun close(): Unit = Unit

    private fun closed(): Nothing = throw IOException("The connection was closed")
}
