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

package com.davils.kourier.imap.mime.parser

internal object Boundaries {
    private const val LINE_FEED: Byte = '\n'.code.toByte()
    private const val CARRIAGE_RETURN: Byte = '\r'.code.toByte()
    private const val DASHES: String = "--"

    fun split(body: ByteArray, boundary: String): List<ByteArray> {
        val delimiter = (DASHES + boundary).encodeToByteArray()
        val starts = lineStarts(body).filter { start -> isDelimiter(body, start, delimiter) }
        return starts.zipWithNext { start, next ->
            partBetween(
                body,
                start,
                next,
            )
        } +
            closingPart(body, starts, delimiter)
    }

    private fun closingPart(body: ByteArray, starts: List<Int>, delimiter: ByteArray): List<ByteArray> {
        val last = starts.lastOrNull()
        if (last == null || isClosing(body, last, delimiter)) return emptyList()
        return listOf(body.copyOfRange(fromIndex = afterLine(body, last), toIndex = body.size))
    }

    private fun partBetween(body: ByteArray, start: Int, next: Int): ByteArray {
        val from = afterLine(body, start)
        val to = beforeLineBreak(body, next)
        return body.copyOfRange(fromIndex = from, toIndex = maxOf(a = from, b = to))
    }

    private fun lineStarts(body: ByteArray): List<Int> =
        listOf(0) + body.indices.filter { index -> body[index] == LINE_FEED }.map { index -> index + 1 }

    private fun isDelimiter(body: ByteArray, start: Int, delimiter: ByteArray): Boolean {
        if (start + delimiter.size > body.size) return false
        return delimiter.indices.all { index -> body[start + index] == delimiter[index] }
    }

    private fun isClosing(body: ByteArray, start: Int, delimiter: ByteArray): Boolean {
        val tail = body.copyOfRange(
            fromIndex = start + delimiter.size,
            toIndex = minOf(a = body.size, b = start + delimiter.size + 2),
        )
        return tail.decodeToString() == DASHES
    }

    private fun afterLine(body: ByteArray, start: Int): Int {
        val feed = (start until body.size).firstOrNull { index -> body[index] == LINE_FEED } ?: return body.size
        return feed + 1
    }

    private fun beforeLineBreak(body: ByteArray, start: Int): Int {
        val withoutFeed = start - 1
        if (body.getOrNull(withoutFeed - 1) == CARRIAGE_RETURN) return withoutFeed - 1
        return maxOf(a = 0, b = withoutFeed)
    }
}
