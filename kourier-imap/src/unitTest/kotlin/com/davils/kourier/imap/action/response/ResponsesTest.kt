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

package com.davils.kourier.imap.action.response

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.content.ContentType
import com.davils.kourier.imap.action.ActionOutcome
import com.davils.kourier.imap.fetch.BodyStructures
import com.davils.kourier.imap.fixture.crlf
import com.davils.kourier.imap.fixture.parsed
import com.davils.kourier.imap.fixture.parsedWith
import com.davils.kourier.imap.fixture.resultOf
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.mailbox.ImapSpecialUse
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapRawMessage
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.mime.parser.MimeLimits
import com.davils.kourier.imap.mime.parser.MimeParser
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.response.ServerResponse
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.io.bytestring.ByteString

private const val VALIDITY: Long = 42L
private const val DEPTH: Int = 8
private const val PARTS: Int = 8
private const val FEW: Int = 1
private const val MESSAGES: Long = 3L
private const val UNSEEN: Long = 1L
private const val UID_NEXT: Long = 7L
private const val SIZE: Long = 120L
private const val THIRD: Long = 3L
private const val COPY: Long = 7L
private const val APPENDED: Long = 9L
private const val SECOND: Int = 2

private val validity: ImapUidValidity = ImapUidValidity(VALIDITY)
private val responses: FetchResponses = FetchResponses(
    BodyStructures(DEPTH),
    MimeParser(MimeLimits(maxParts = PARTS, maxDepth = DEPTH)),
)
private val ref: ImapMessageRef = ImapMessageRef(validity, ImapUid(1L))

private const val STRUCTURE: String = """("TEXT" "PLAIN" NIL NIL NIL "BASE64" 4 1)"""
private const val ENVELOPE: String = "(NIL \"hi\" NIL NIL NIL NIL NIL NIL NIL NIL)"
private const val ITEMS: String = "ENVELOPE $ENVELOPE BODYSTRUCTURE $STRUCTURE"
private const val UNREQUESTED: Int = 9

private fun fetchOf(uid: Int, items: String): String =
    """* $uid FETCH (UID $uid FLAGS (\Seen) INTERNALDATE "01-Nov-2026 08:30:00 +0000" RFC822.SIZE 120 $items)"""

private fun data(line: String): ServerResponse.Data = parsed(line) as ServerResponse.Data

private fun withLiteral(line: String, literal: String): CommandResult {
    val untagged = parsedWith(lines = listOf(line, ")"), literals = listOf(literal))
    return CommandResult(listOf(untagged), resultOf().completion)
}

class ResponsesTest : FunSpec({
    context("search results") {
        test("are sorted and free of duplicates") {
            val result = resultOf("* SEARCH 3 1", "* SEARCH 3 2")

            val searched = responses.searched(result, validity)

            searched.uids.map(ImapUid::value) shouldContainExactly listOf(1L, 2L, THIRD)
        }
    }

    context("summaries") {
        test("keep only requested messages with an envelope") {
            val result = resultOf(
                fetchOf(SECOND, ITEMS),
                fetchOf(1, ITEMS),
                fetchOf(UNREQUESTED, ITEMS),
                "* 3 FETCH (FLAGS (\\Seen))",
            )
            val set = ImapMessageSet(validity, listOf(ImapUid(1L), ImapUid(2L)))

            val summaries = responses.summaries(result, set)

            summaries.map { summary -> summary.ref.uid.value } shouldContainExactly listOf(1L, 2L)
            summaries.first().size shouldBe SIZE
            summaries.first().envelope.subject shouldBe "hi"
        }

        test("skip fetches without a uid and refuse a missing internal date") {
            responses.raw(resultOf("* 1 FETCH (FLAGS ())"), ref).shouldBeNull()
            responses.raw(resultOf("* 1 FETCH (UID 2 BODY[] \"x\")"), ref).shouldBeNull()
            responses.raw(resultOf("* 1 FETCH (UID 1 BODY[] NIL)"), ref).shouldBeNull()
            shouldThrow<ImapProtocolException> {
                responses.summaries(
                    resultOf("* 1 FETCH (UID 1 INTERNALDATE NIL ENVELOPE $ENVELOPE)"),
                    ImapMessageSet(validity, emptyList()),
                )
            }
        }

        test("refuse an internal date they cannot read") {
            val result = resultOf("* 1 FETCH (UID 1 INTERNALDATE \"never\" ENVELOPE $ENVELOPE)")

            shouldThrow<ImapProtocolException> {
                responses.summaries(
                    result,
                    ImapMessageSet(validity, emptyList()),
                )
            }
        }
    }

    context("raw messages and parts") {
        test("read the body of the requested message") {
            val result = withLiteral(line = "* 1 FETCH (UID 1 BODY[] {7}", literal = "Subject")

            responses.raw(result, ref)?.content shouldBe ByteString("Subject".encodeToByteArray())
            responses.raw(resultOf("* 1 FETCH (UID 1)"), ref).shouldBeNull()
            responses.raw(resultOf(), ref).shouldBeNull()
        }

        test("decode a part by its structure") {
            val result = withLiteral(line = "* 1 FETCH (UID 1 BODYSTRUCTURE $STRUCTURE BODY[1] {4}", literal = "aGk=")

            val part = responses.part(result, ImapUid(1L), "1")

            part?.content shouldBe ByteString("hi".encodeToByteArray())
            part?.type shouldBe ContentType.TEXT_PLAIN
            responses.part(result, ImapUid(1L), "2").shouldBeNull()
            responses.part(resultOf("* 1 FETCH (UID 1 BODYSTRUCTURE $STRUCTURE)"), ImapUid(1L), "1").shouldBeNull()
            responses.part(resultOf(), ImapUid(1L), "1").shouldBeNull()
        }

        test("parse a mail and report a mail beyond the limits") {
            val raw = ImapRawMessage(ref, ByteString("Subject: hi\r\n\r\nbody".encodeToByteArray()))
            val text = crlf("Content-Type: multipart/mixed; boundary=a", "", "--a", "", "x", "--a--")
            val nested = ImapRawMessage(ref, ByteString(text.encodeToByteArray()))
            val strict = FetchResponses(BodyStructures(DEPTH), MimeParser(MimeLimits(maxParts = FEW, maxDepth = DEPTH)))

            val done = responses.mail(raw).shouldBeInstanceOf<ActionOutcome.Done<*>>()
            done.value.shouldBeInstanceOf<Any>()
            responses.mail(null) shouldBe ActionOutcome.Done(null)
            val failed = strict.mail(nested).shouldBeInstanceOf<ActionOutcome.Failed>()
            failed.failure.shouldBeInstanceOf<ImapFailure.ProtocolViolation>()
        }
    }

    context("mailboxes") {
        test("are listed with their attributes") {
            val selectable = MailboxResponses.infoOf(data("""* LIST (\HasChildren \Archive) "/" Archive"""))
            val hidden = MailboxResponses.infoOf(data("""* LIST (\Noselect \HasNoChildren) NIL "&AOQ-""""))
            val ghost = MailboxResponses.infoOf(data("""* LIST (\NonExistent) "/" x"""))

            selectable.specialUse shouldBe ImapSpecialUse.Archive
            selectable.hasChildren shouldBe true
            selectable.isSelectable shouldBe true
            selectable.delimiter shouldBe '/'
            hidden.name shouldBe ImapMailboxName("ä")
            hidden.delimiter.shouldBeNull()
            hidden.hasChildren shouldBe false
            hidden.isSelectable shouldBe false
            ghost.isSelectable shouldBe false
            ghost.hasChildren.shouldBeNull()
            shouldThrow<ImapProtocolException> { MailboxResponses.infoOf(data("* LIST () \"/\" NIL")) }
        }

        test("report their status") {
            val status = MailboxResponses.statusOf(
                ImapMailboxName.INBOX,
                resultOf("* STATUS INBOX (MESSAGES 3 UNSEEN 1 UIDNEXT 7 UIDVALIDITY 42 ODD)"),
            )

            status.messages shouldBe MESSAGES
            status.unseen shouldBe UNSEEN
            status.uidNext shouldBe ImapUid(UID_NEXT)
            status.uidValidity shouldBe validity
            shouldThrow<ImapProtocolException> {
                MailboxResponses.statusOf(ImapMailboxName.INBOX, resultOf("* STATUS INBOX (MESSAGES x)"))
            }
            shouldThrow<ImapProtocolException> { MailboxResponses.statusOf(ImapMailboxName.INBOX, resultOf()) }
            shouldThrow<ImapProtocolException> {
                MailboxResponses.statusOf(ImapMailboxName.INBOX, resultOf("* STATUS INBOX (NIL 1 MESSAGES NIL)"))
            }
        }
    }

    context("codes") {
        test("name the uids of copies and appended messages") {
            val copied = resultOf("* OK [COPYUID 42 1:2 7:8] moved")
            val appended = resultOf(completion = "K1 OK [APPENDUID 42 9] done")

            val copies = CodeResponses.copiedOf(copied)

            copies?.uids.orEmpty().map(ImapUid::value) shouldContainExactly listOf(COPY, COPY + 1)
            CodeResponses.appendedOf(appended) shouldBe ImapMessageRef(validity, ImapUid(APPENDED))
        }

        test("are absent or incomplete") {
            CodeResponses.copiedOf(resultOf()).shouldBeNull()
            CodeResponses.copiedOf(resultOf("* OK [COPYUID x 1 2] moved")).shouldBeNull()
            CodeResponses.copiedOf(resultOf("* OK [COPYUID 42 1] moved")).shouldBeNull()
            CodeResponses.appendedOf(resultOf()).shouldBeNull()
            CodeResponses.appendedOf(resultOf(completion = "K1 OK [APPENDUID 42] done")).shouldBeNull()
            CodeResponses.appendedOf(resultOf(completion = "K1 OK [APPENDUID x 1] done")).shouldBeNull()
        }
    }
})
