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

package com.davils.kourier.imap.fixture

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.transport.MailConnection
import com.davils.kourier.core.transport.MailTransport
import java.io.IOException
import kotlin.time.Duration

private const val CRLF: String = "\r\n"
private const val DONE: String = "OK done"
private const val LOGGED_IN: String = "OK [CAPABILITY IMAP4rev1 UIDPLUS] logged in"

internal class FakeImapServer : MailTransport {
    val completions: MutableMap<String, ArrayDeque<String>> = mutableMapOf(
        "AUTHENTICATE" to ArrayDeque(),
        "NOOP" to ArrayDeque(),
    )

    val untagged: MutableMap<String, String> = mutableMapOf()

    val failures: MutableMap<String, Throwable> = mutableMapOf()

    val commands: MutableList<String> = mutableListOf()

    var greeting: String = "* OK [CAPABILITY IMAP4rev1 SASL-IR AUTH=PLAIN AUTH=XOAUTH2] ready"

    var connectFailure: IOException? = null

    var connections: Int = 0

    var closings: Int = 0

    override suspend fun connect(): MailConnection {
        connectFailure?.let { failure -> throw failure }
        connections += 1
        return Connection()
    }

    fun complete(verb: String, completion: String) {
        completions.getValue(verb).addLast(completion)
    }

    private fun completionOf(verb: String): String {
        val scripted = completions[verb]?.removeFirstOrNull()
        return scripted ?: LOGGED_IN.takeIf { verb == "AUTHENTICATE" } ?: DONE
    }

    private inner class Connection : MailConnection {
        private val pending = ArrayDeque(listOf(greeting))

        override val isSecure: Boolean get() = true

        override suspend fun readLine(timeout: Duration, maxLength: Int): ByteArray? =
            pending.removeFirstOrNull()?.encodeToByteArray()

        override suspend fun awaitReadable(timeout: Duration): Boolean = pending.isNotEmpty()

        override suspend fun readBytes(count: Int, timeout: Duration): ByteArray = ByteArray(count)

        override suspend fun write(bytes: ByteArray) {
            val line = bytes.decodeToString().removeSuffix(CRLF)
            val (tag, command) = line.split(' ', limit = 2)
            val verb = command.substringBefore(' ')
            commands += command
            failures[verb]?.let { failure -> throw failure }
            untagged[verb]?.let { response -> pending.addLast(response) }
            pending.addLast("$tag ${completionOf(verb)}")
        }

        override suspend fun upgradeToTls() {
            error("The fake server is secured from the start")
        }

        override fun close() {
            closings += 1
        }
    }
}
