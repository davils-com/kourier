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
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private const val EXISTS: Long = 3L

private val done: ImapResponse = ImapResponse(ImapStatus.Ok, ImapResponseCode(name = "UIDNEXT", text = "9"), "done")

private val result: CommandResult = CommandResult(
    untagged = listOf(
        ServerResponse.Status(
            ImapResponse(ImapStatus.Ok, ImapResponseCode(name = "UIDVALIDITY", text = "42"), "valid"),
        ),
        ServerResponse.Status(ImapResponse(ImapStatus.Ok, null, "nothing")),
        ServerResponse.Numbered(EXISTS, "EXISTS", emptyList()),
        ServerResponse.Data("FLAGS", emptyList()),
    ),
    completion = done,
)

class CommandResultTest : FunSpec({
    context("a command result") {
        test("finds its data and numbered responses by name") {
            result.data("FLAGS").size shouldBe 1
            result.data("LIST").size shouldBe 0
            result.numbered("EXISTS").single().number shouldBe EXISTS
            result.isSuccess shouldBe true
        }

        test("finds the texts of a code in untagged responses and the completion") {
            result.codes("UIDVALIDITY") shouldContainExactly listOf("42")
            result.codes("UIDNEXT") shouldContainExactly listOf("9")
        }
    }

    context("responses") {
        test("render with their status and code") {
            done.toString() shouldBe "OK [UIDNEXT 9] done"
            ImapResponse(ImapStatus.No, null, "no").toString() shouldBe "NO no"
            done.isTransient shouldBe false
        }

        test("are transient while the server is busy") {
            listOf("UNAVAILABLE", "INUSE", "LIMIT").forEach { name ->
                ImapResponse(ImapStatus.No, ImapResponseCode(name, null), "busy").isTransient shouldBe true
            }
            ImapResponseCode("ALERT", null).toString() shouldBe "ALERT"
        }
    }
})
