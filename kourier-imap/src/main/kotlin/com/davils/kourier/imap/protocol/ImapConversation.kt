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

package com.davils.kourier.imap.protocol

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.transport.MailConnection
import com.davils.kourier.imap.protocol.command.CommandEncoding
import com.davils.kourier.imap.protocol.command.ImapCommand
import com.davils.kourier.imap.protocol.response.ResponseParser
import com.davils.kourier.imap.protocol.response.ResponseReader
import com.davils.kourier.imap.protocol.response.ServerResponse
import kotlin.time.Duration

internal class ImapConversation(
    private val connection: MailConnection,
    private val timeouts: ConversationTimeouts,
    limits: ProtocolLimits,
) {
    private val reader = ResponseReader(connection, limits)

    private val parser = ResponseParser(limits.maxDepth)

    private var encoding = CommandEncoding(isLiteralPlus = false)

    private var counter = 0

    val isSecure: Boolean get() = connection.isSecure

    fun useLiteralPlus(isOffered: Boolean) {
        encoding = CommandEncoding(isOffered)
    }

    suspend fun next(timeout: Duration = timeouts.command): ServerResponse =
        parser.parse(reader.read(timeout, timeouts.transfer))

    suspend fun execute(command: ImapCommand, respond: suspend (String) -> String = UNEXPECTED): CommandResult {
        val tag = nextTag()
        val encoded = encoding.encode(tag, command)
        val untagged = mutableListOf<ServerResponse>()
        for (chunk in encoded.chunks.dropLast(1)) {
            connection.write(chunk)
            val refusal = continued(tag, untagged)
            if (refusal != null) return CommandResult(untagged, refusal)
        }
        connection.write(encoded.chunks.last())
        return CommandResult(untagged, completed(tag, untagged, respond))
    }

    suspend fun startIdle(): IdleStart {
        val tag = nextTag()
        val untagged = mutableListOf<ServerResponse>()
        connection.write(CommandEncoding.line("$tag $IDLE"))
        val refusal = continued(tag, untagged) ?: return IdleStart.Idling(tag, untagged)
        return IdleStart.Refused(CommandResult(untagged, refusal))
    }

    suspend fun awaitIdle(timeout: Duration): ServerResponse? {
        if (!connection.awaitReadable(timeout)) return null
        return next(timeouts.command)
    }

    suspend fun stopIdle(idling: IdleStart.Idling): CommandResult {
        val tag = idling.tag
        val untagged = mutableListOf<ServerResponse>()
        connection.write(CommandEncoding.DONE)
        return CommandResult(untagged, completed(tag, untagged, UNEXPECTED))
    }

    suspend fun upgradeToTls() {
        connection.upgradeToTls()
    }

    fun close() {
        connection.close()
    }

    private suspend fun continued(tag: String, untagged: MutableList<ServerResponse>): ImapResponse? {
        while (true) {
            when (val response = next()) {
                is ServerResponse.Continuation -> return null
                is ServerResponse.Tagged -> return completionOf(tag, response)
                is ServerResponse.Status, is ServerResponse.Numbered, is ServerResponse.Data -> untagged += response
            }
        }
    }

    private suspend fun completed(
        tag: String,
        untagged: MutableList<ServerResponse>,
        respond: suspend (String) -> String,
    ): ImapResponse {
        while (true) {
            when (val response = next()) {
                is ServerResponse.Tagged -> return completionOf(tag, response)
                is ServerResponse.Continuation -> answer(response, respond)
                is ServerResponse.Status, is ServerResponse.Numbered, is ServerResponse.Data -> untagged += response
            }
        }
    }

    private suspend fun answer(continuation: ServerResponse.Continuation, respond: suspend (String) -> String) {
        connection.write(CommandEncoding.line(respond(continuation.text)))
    }

    private fun completionOf(tag: String, response: ServerResponse.Tagged): ImapResponse {
        if (response.tag != tag) throw ImapProtocolException("The server completed ${response.tag} instead of $tag")
        return response.response
    }

    private fun nextTag(): String {
        counter += 1
        return TAG_PREFIX + counter.toString().padStart(TAG_DIGITS, '0')
    }

    private companion object {
        private const val TAG_PREFIX: String = "K"
        private const val TAG_DIGITS: Int = 4
        private const val IDLE: String = "IDLE"
        private val UNEXPECTED: suspend (String) -> String = { _ ->
            throw ImapProtocolException("The server asked for a continuation nobody expects")
        }
    }
}
