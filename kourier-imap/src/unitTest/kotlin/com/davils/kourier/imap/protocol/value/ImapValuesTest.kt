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

package com.davils.kourier.imap.protocol.value

import com.davils.kourier.imap.protocol.ImapProtocolException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val NUMBER: Long = 7L

private val text: ImapValue = ImapValue.Text("hi".encodeToByteArray())
private val list: ImapValue = ImapValue.Items(listOf(text))

class ImapValuesTest : FunSpec({
    context("texts") {
        test("are read from every scalar") {
            ImapValue.Atom("a").textOrNull() shouldBe "a"
            ImapValue.Number(NUMBER).textOrNull() shouldBe "7"
            text.textOrNull() shouldBe "hi"
            ImapValue.Nil.textOrNull().shouldBeNull()
            text.toString() shouldBe "Text(hi)"
        }

        test("are not read from a list") {
            shouldThrow<ImapProtocolException> { list.textOrNull() }
        }
    }

    context("bytes") {
        test("are read from strings and scalars") {
            text.bytesOrNull()?.decodeToString() shouldBe "hi"
            val atom = ImapValue.Atom("a").bytesOrNull()
            atom?.decodeToString() shouldBe "a"
            ImapValue.Nil.bytesOrNull().shouldBeNull()
        }
    }

    context("numbers") {
        test("are read from numbers only") {
            ImapValue.Number(NUMBER).number() shouldBe NUMBER
            shouldThrow<ImapProtocolException> { ImapValue.Atom("x").number() }
        }
    }

    context("lists") {
        test("are read from lists and nil only") {
            list.items() shouldBe listOf(text)
            ImapValue.Nil.items().shouldBeEmpty()
            shouldThrow<ImapProtocolException> { text.items() }
        }

        test("refuse an index they do not have") {
            listOf(text).valueAt(0) shouldBe text
            shouldThrow<ImapProtocolException> { listOf(text).valueAt(1) }
        }
    }
})
