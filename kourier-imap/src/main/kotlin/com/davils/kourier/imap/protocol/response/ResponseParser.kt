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

package com.davils.kourier.imap.protocol.response

import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.ImapResponse
import com.davils.kourier.imap.protocol.ImapResponseCode
import com.davils.kourier.imap.protocol.ImapStatus

internal class ResponseParser(private val maxDepth: Int) {
    private val starters: Map<Int, (ResponseCursor) -> ServerResponse> = mapOf(
        PLUS to ::continuation,
        STAR to ::untagged,
    )

    fun parse(raw: RawResponse): ServerResponse {
        val cursor = ResponseCursor(raw, maxDepth)
        val starter = starters[cursor.peek()] ?: ::tagged
        return starter(cursor)
    }

    private fun continuation(cursor: ResponseCursor): ServerResponse.Continuation {
        cursor.skip('+')
        cursor.skipSpaces()
        return ServerResponse.Continuation(cursor.rest())
    }

    private fun untagged(cursor: ResponseCursor): ServerResponse {
        cursor.skip('*')
        cursor.skip(' ')
        val first = cursor.atom()
        val number = first.takeIf { word -> word.all(Char::isDigit) }?.toLongOrNull()
        if (number != null) return numbered(number, cursor)
        return named(first.uppercase(), cursor)
    }

    private fun named(name: String, cursor: ResponseCursor): ServerResponse {
        val status = STATUSES[name] ?: return ServerResponse.Data(name, cursor.values())
        return ServerResponse.Status(responseOf(status, cursor))
    }

    private fun numbered(number: Long, cursor: ResponseCursor): ServerResponse.Numbered {
        cursor.skip(' ')
        val name = cursor.atom().uppercase()
        return ServerResponse.Numbered(number, name, cursor.values())
    }

    private fun tagged(cursor: ResponseCursor): ServerResponse.Tagged {
        val tag = cursor.atom()
        cursor.skip(' ')
        val word = cursor.atom().uppercase()
        val status = STATUSES[word]?.takeIf { found -> found in TAGGED }
            ?: throw ImapProtocolException("The server completed $tag with '$word'")
        return ServerResponse.Tagged(tag, responseOf(status, cursor))
    }

    private fun responseOf(status: ImapStatus, cursor: ResponseCursor): ImapResponse {
        cursor.skipSpaces()
        val code = codeOf(cursor)
        cursor.skipSpaces()
        return ImapResponse(status = status, code = code, text = cursor.rest())
    }

    private fun codeOf(cursor: ResponseCursor): ImapResponseCode? {
        if (cursor.peek() != OPEN_BRACKET) return null
        cursor.skip('[')
        val name = cursor.until(' ', ']')
        cursor.skipSpaces()
        val text = cursor.until(']')
        cursor.skip(']')
        return ImapResponseCode(name = name.uppercase(), text = text.takeIf { found -> found.isNotEmpty() })
    }

    private companion object {
        private const val PLUS: Int = '+'.code
        private const val STAR: Int = '*'.code
        private const val OPEN_BRACKET: Int = '['.code
        private val STATUSES: Map<String, ImapStatus> = mapOf(
            "OK" to ImapStatus.Ok,
            "NO" to ImapStatus.No,
            "BAD" to ImapStatus.Bad,
            "BYE" to ImapStatus.Bye,
            "PREAUTH" to ImapStatus.PreAuth,
        )
        private val TAGGED: Set<ImapStatus> = setOf(ImapStatus.Ok, ImapStatus.No, ImapStatus.Bad)
    }
}
