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

package com.davils.kourier.smtp.fixture

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.transport.MailConnection
import com.davils.kourier.core.transport.MailTransport
import java.io.IOException
import kotlin.time.Duration

private const val CRLF: String = "\r\n"
private const val TERMINATOR: String = "\r\n.\r\n"
private const val START_DATA: String = "354"
private const val CHALLENGE: String = "334"
private const val CODE_LENGTH: Int = 3
private const val LOGIN: String = "LOGIN"
private const val FALLBACK: String = "250 2.0.0 ok"
private val loginVerbs: List<String> = listOf("PASSWORD", "USER")
private val specialVerbs: Map<String, String> = mapOf("AUTH $LOGIN" to LOGIN)
private val defaults: Map<String, String> = mapOf(
    "HELO" to "250 fake.example",
    "STARTTLS" to "220 2.0.0 ready",
    "DATA" to "354 go ahead",
    "BODY" to "250 2.0.0 queued",
    "QUIT" to "221 2.0.0 bye",
    "" to "535 5.7.8 invalid token",
    "AUTH" to "235 2.7.0 authenticated",
    LOGIN to "334 VXNlcm5hbWU6",
    "USER" to "334 UGFzc3dvcmQ6",
    "PASSWORD" to "235 2.7.0 authenticated",
)

internal class FakeSmtpServer : MailTransport {
    val extensions: MutableList<String> = mutableListOf(
        "PIPELINING",
        "SIZE 10485760",
        "STARTTLS",
        "AUTH PLAIN LOGIN XOAUTH2",
        "8BITMIME",
        "SMTPUTF8",
        "ENHANCEDSTATUSCODES",
    )

    val replies: MutableMap<String, ArrayDeque<String>> = mutableMapOf()

    val failures: MutableMap<String, Throwable> = mutableMapOf()

    val writeFailures: MutableMap<String, Throwable> = mutableMapOf()

    val commands: MutableList<String> = mutableListOf()

    val messages: MutableList<String> = mutableListOf()

    var greeting: String = "220 fake.example ESMTP"

    var connectFailure: IOException? = null

    var tlsFailure: IOException? = null

    var connections: Int = 0

    var closings: Int = 0

    var isSecureFromStart: Boolean = false

    override suspend fun connect(): MailConnection {
        connectFailure?.let { failure -> throw failure }
        connections += 1
        return Connection()
    }

    fun reply(verb: String, vararg lines: String) {
        val queue = replies.getOrPut(verb) { ArrayDeque() }
        queue.addAll(lines)
    }

    private fun defaultReply(verb: String): String {
        if (verb != "EHLO") return defaults[verb] ?: FALLBACK
        return (listOf("fake.example") + extensions).joinToString("\n") { line -> "250 $line" }
    }

    private inner class Connection : MailConnection {
        private val pending = ArrayDeque<Result<String>>()

        private val data = StringBuilder()

        private var isData = false

        private var loginSteps = 0

        override var isSecure: Boolean = isSecureFromStart

        init {
            enqueue(greeting)
        }

        override suspend fun readLine(timeout: Duration, maxLength: Int): ByteArray? {
            val line = pending.removeFirstOrNull() ?: return null
            return line.getOrThrow().encodeToByteArray()
        }

        override suspend fun awaitReadable(timeout: Duration): Boolean = pending.isNotEmpty()

        override suspend fun readBytes(count: Int, timeout: Duration): ByteArray = ByteArray(count)

        override suspend fun write(bytes: ByteArray) {
            val text = bytes.decodeToString()
            if (isData) return written(text)
            val lines = text.removeSuffix(CRLF).split(CRLF)
            lines.forEach { line -> received(line) }
        }

        override suspend fun upgradeToTls() {
            tlsFailure?.let { failure -> throw failure }
            isSecure = true
        }

        override fun close() {
            closings += 1
        }

        private fun written(text: String) {
            writeFailures["BODY"]?.let { failure -> throw failure }
            data.append(text)
            if (!data.endsWith(TERMINATOR)) return
            isData = false
            messages += data.removeSuffix(TERMINATOR).toString()
            data.clear()
            answer("BODY")
        }

        private fun received(line: String) {
            commands += line
            val verb = verbOf(line)
            writeFailures[verb]?.let { failure -> throw failure }
            answer(verb)
        }

        private fun verbOf(line: String): String {
            if (loginSteps > 0) return nextLoginVerb()
            return specialVerbs[line] ?: line.substringBefore(' ').uppercase()
        }

        private fun nextLoginVerb(): String {
            loginSteps -= 1
            return loginVerbs[loginSteps]
        }

        private fun answer(verb: String) {
            val failure = failures[verb]
            if (failure != null) {
                pending.addLast(Result.failure(failure))
                return
            }
            val reply = replies[verb]?.removeFirstOrNull() ?: defaultReply(verb)
            enqueue(reply)
            if (verb == "DATA" && reply.startsWith(START_DATA)) isData = true
            if (verb == LOGIN && reply.startsWith(CHALLENGE)) loginSteps = loginVerbs.size
        }

        private fun enqueue(reply: String) {
            val lines = reply.split("\n")
            lines.forEachIndexed { index, line ->
                val separator = "-".takeIf { index < lines.lastIndex } ?: " "
                pending.addLast(
                    Result.success(
                        line.replaceRange(
                            startIndex = CODE_LENGTH,
                            endIndex = CODE_LENGTH + 1,
                            replacement = separator,
                        ),
                    ),
                )
            }
        }
    }
}
