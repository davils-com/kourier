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

package com.davils.kourier.imap.protocol

import com.davils.kourier.imap.protocol.response.ServerResponse
import com.davils.kourier.imap.protocol.value.ImapValue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith

private const val LIMIT: Long = 1024L
private const val CAPABILITY: String = "CAPABILITY"

private val full: Capabilities = Capabilities.of(
    listOf(
        "imap4rev1", "STARTTLS", "LOGINDISABLED", "SASL-IR", "LITERAL+", "IDLE", "MOVE", "UIDPLUS", "UNSELECT",
        "AUTH=PLAIN", "AUTH=XOAUTH2", "APPENDLIMIT=1024",
    ),
)

class CapabilitiesTest : FunSpec({
    context("offered capabilities") {
        test("are read case insensitive") {
            full.isStartTlsOffered shouldBe true
            full.isLoginDisabled shouldBe true
            full.isSaslIrOffered shouldBe true
            full.isLiteralPlusOffered shouldBe true
            full.isIdleOffered shouldBe true
            full.isMoveOffered shouldBe true
            full.isUidPlusOffered shouldBe true
            full.isUnselectOffered shouldBe true
            full.authentication shouldBe setOf("PLAIN", "XOAUTH2")
            full.appendLimit shouldBe LIMIT
            full.toString() shouldStartWith "Capabilities("
        }

        test("are absent from none") {
            Capabilities.NONE.isIdleOffered shouldBe false
            Capabilities.NONE.authentication shouldBe emptySet()
            Capabilities.NONE.appendLimit.shouldBeNull()
            Capabilities.of(listOf("APPENDLIMIT")).appendLimit.shouldBeNull()
        }
    }

    context("sources") {
        test("are the code of a response") {
            val response = ImapResponse(
                ImapStatus.Ok,
                ImapResponseCode(name = CAPABILITY, text = "IMAP4rev1  IDLE"),
                "ready",
            )

            val alert = ImapResponse(ImapStatus.Ok, ImapResponseCode("ALERT", null), "x")
            val empty = ImapResponse(ImapStatus.Ok, ImapResponseCode(CAPABILITY, null), "x")

            Capabilities.ofCode(response)?.isIdleOffered shouldBe true
            Capabilities.ofCode(ImapResponse(ImapStatus.Ok, null, "ready")).shouldBeNull()
            Capabilities.ofCode(alert).shouldBeNull()
            Capabilities.ofCode(empty)?.isIdleOffered shouldBe false
        }

        test("are the last capability data among untagged responses") {
            val responses = listOf(
                ServerResponse.Data(CAPABILITY, listOf(ImapValue.Atom("IMAP4rev1"))),
                ServerResponse.Data("FLAGS", emptyList()),
                ServerResponse.Data(CAPABILITY, listOf(ImapValue.Atom("MOVE"))),
            )

            Capabilities.ofResponses(responses)?.isMoveOffered shouldBe true
            Capabilities.ofResponses(emptyList()).shouldBeNull()
        }
    }
})
