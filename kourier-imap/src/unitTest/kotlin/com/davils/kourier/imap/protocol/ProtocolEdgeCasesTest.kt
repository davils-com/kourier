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
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.action.then
import com.davils.kourier.imap.codec.ImapDates
import com.davils.kourier.imap.codec.ModifiedUtf7
import com.davils.kourier.imap.fixture.parsed
import com.davils.kourier.imap.fixture.parsedWith
import com.davils.kourier.imap.fixture.valueOf
import com.davils.kourier.imap.protocol.response.ServerResponse
import com.davils.kourier.imap.protocol.value.ImapValue
import com.davils.kourier.imap.protocol.value.bytesOrNull
import com.davils.kourier.imap.protocol.value.items
import com.davils.kourier.imap.protocol.value.textOrNull
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val NUMBER: Long = 3L

class ProtocolEdgeCasesTest : FunSpec({
    context("values") {
        test("turn numbers and lists into bytes or refuse them") {
            val bytes = ImapValue.Number(NUMBER).bytesOrNull()
            bytes?.decodeToString() shouldBe "3"
            shouldThrow<ImapProtocolException> { ImapValue.Items(emptyList()).bytesOrNull() }
            shouldThrow<ImapProtocolException> { ImapValue.Number(NUMBER).items() }
            shouldThrow<ImapProtocolException> { ImapValue.Atom("a").items() }
        }
    }

    context("responses") {
        test("read values that follow a literal on the next line") {
            val data = parsedWith(
                lines = listOf("* X {1}", " b"),
                literals = listOf("a"),
            ).shouldBeInstanceOf<ServerResponse.Data>()

            data.values.map { value -> value.textOrNull() } shouldBe listOf("a", "b")
        }

        test("refuse a literal marker in the middle of a line") {
            shouldThrow<ImapProtocolException> { parsedWith(lines = listOf("* X {1} y", ")"), listOf("a")) }
        }

        test("refuse a tagged response with an unknown status") {
            shouldThrow<ImapProtocolException> { parsed("K1 MAYBE later") }
        }

        test("read an empty list") {
            valueOf("()") shouldBe ImapValue.Items(emptyList())
        }
    }

    context("codecs") {
        test("shift control characters too") {
            ModifiedUtf7.decode(ModifiedUtf7.encode("a\tb")) shouldBe "a\tb"
        }

        test("refuse a date without the expected shape") {
            ImapDates.parse("").shouldBeNull()
        }
    }

    context("action outcomes") {
        test("continue after success and stop after a failure") {
            val failed = ActionOutcome.Failed(com.davils.kourier.imap.outcome.ImapFailure.TlsUnavailable)

            ActionOutcome.Done(1).then { value -> ActionOutcome.Done(value + 1) } shouldBe ActionOutcome.Done(2)
            failed.then { _: Int -> ActionOutcome.Done(1) } shouldBe failed
        }
    }
})
