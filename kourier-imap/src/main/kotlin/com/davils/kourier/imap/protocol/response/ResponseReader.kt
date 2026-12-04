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

package com.davils.kourier.imap.protocol.response

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.transport.MailConnection
import com.davils.kourier.imap.protocol.ImapClosedException
import com.davils.kourier.imap.protocol.ImapTooLargeException
import com.davils.kourier.imap.protocol.ProtocolLimits
import kotlin.time.Duration

internal class ResponseReader(private val connection: MailConnection, private val limits: ProtocolLimits) {
    suspend fun read(timeout: Duration, transferTimeout: Duration): RawResponse {
        val lines = mutableListOf(line(timeout))
        val literals = mutableListOf<ByteArray>()
        var size = LiteralMarker.sizeOf(lines.last())
        while (size != null) {
            if (size > limits.maxLiteral) throw ImapTooLargeException(size, limits.maxLiteral)
            literals += connection.readBytes(size.toInt(), transferTimeout)
            lines += line(timeout)
            size = LiteralMarker.sizeOf(lines.last())
        }
        return RawResponse(lines, literals)
    }

    private suspend fun line(timeout: Duration): ByteArray =
        connection.readLine(timeout, limits.maxLineLength) ?: throw ImapClosedException()
}
