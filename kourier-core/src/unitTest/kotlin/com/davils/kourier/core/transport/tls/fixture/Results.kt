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

import java.nio.ByteBuffer
import javax.net.ssl.SSLEngineResult
import javax.net.ssl.SSLEngineResult.HandshakeStatus
import javax.net.ssl.SSLEngineResult.Status

internal fun resultOf(status: Status, consumed: Int = 0, produced: Int = 0): SSLEngineResult =
    SSLEngineResult(status, HandshakeStatus.NOT_HANDSHAKING, consumed, produced)

internal fun copying(): Step = { source, target ->
    val count = minOf(a = source.remaining(), b = target.remaining())
    val slice = source.slice(source.position(), count)
    target.put(slice)
    source.position(source.position() + count)
    resultOf(status = Status.OK, consumed = count, produced = count)
}

internal fun status(status: Status): Step = { _: ByteBuffer, _: ByteBuffer -> resultOf(status) }
