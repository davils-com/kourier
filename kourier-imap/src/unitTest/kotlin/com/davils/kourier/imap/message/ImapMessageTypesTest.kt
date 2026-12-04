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

package com.davils.kourier.imap.message

import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.mailbox.ImapMailboxName
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

private const val VALIDITY: Long = 42L
private const val FIRST: Long = 1L
private const val SECOND: Long = 2L
private const val TOO_LARGE: Long = 0x1_0000_0000L

private val validity: ImapUidValidity = ImapUidValidity(VALIDITY)

private fun partOf(disposition: ImapDisposition?, parameters: Map<String, String> = emptyMap()) =
    ImapBodyStructure.Part(
        section = "1",
        type = ContentType.PDF,
        parameters = parameters,
        id = null,
        description = null,
        encoding = "base64",
        size = FIRST,
        disposition = disposition,
        nested = null,
    )

class ImapMessageTypesTest : FunSpec({
    context("uids") {
        test("lie in the range of an unsigned 32 bit number") {
            ImapUid(FIRST) shouldBe ImapUid(FIRST)
            (ImapUid(FIRST) < ImapUid(SECOND)) shouldBe true
            ImapUid(FIRST).toString() shouldBe "1"
            validity.toString() shouldBe "42"
            shouldThrow<IllegalArgumentException> { ImapUid(0L) }
            shouldThrow<IllegalArgumentException> { ImapUid(TOO_LARGE) }
        }
    }

    context("message sets") {
        test("know their refs and whether they are empty") {
            val set = ImapMessageSet(validity, listOf(ImapUid(FIRST), ImapUid(SECOND)))

            set.isEmpty shouldBe false
            set.refs shouldContainExactly listOf(
                ImapMessageRef(validity, ImapUid(FIRST)),
                ImapMessageRef(validity, ImapUid(SECOND)),
            )
            ImapMessageSet.of(set.refs.first()).uids shouldContainExactly listOf(ImapUid(FIRST))
            ImapMessageSet(validity, emptyList()).isEmpty shouldBe true
        }
    }

    context("flags") {
        test("are system flags or keywords") {
            listOf(
                ImapFlag.SEEN,
                ImapFlag.ANSWERED,
                ImapFlag.FLAGGED,
                ImapFlag.DELETED,
                ImapFlag.DRAFT,
            ).all { flag -> flag.isValid } shouldBe true
            ImapFlag("Escalated").isValid shouldBe true
            ImapFlag("two words").isValid shouldBe false
            ImapFlag("(x)").isValid shouldBe false
            ImapFlag.SEEN.toString() shouldBe "\\Seen"
        }
    }

    context("mailbox names") {
        test("are not empty and hold no control characters") {
            ImapMailboxName.INBOX.isValid shouldBe true
            ImapMailboxName("").isValid shouldBe false
            ImapMailboxName("a\r\nb").isValid shouldBe false
            ImapMailboxName("Sent").toString() shouldBe "Sent"
        }
    }

    context("parts") {
        test("are attachments by their disposition or a file name") {
            partOf(ImapDisposition("attachment", emptyMap())).isAttachment shouldBe true
            partOf(ImapDisposition("inline", mapOf("filename" to "a.pdf"))).filename shouldBe "a.pdf"
            partOf(null, mapOf("name" to "b.pdf")).isAttachment shouldBe true
            partOf(ImapDisposition("INLINE", emptyMap())).isAttachment shouldBe false
            partOf(null).isAttachment shouldBe false
        }
    }
})
