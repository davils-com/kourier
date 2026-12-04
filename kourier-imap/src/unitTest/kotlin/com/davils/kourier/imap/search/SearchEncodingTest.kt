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

package com.davils.kourier.imap.search

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.size.DataSize
import com.davils.kourier.imap.fixture.crlf
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.protocol.command.CommandEncoding
import com.davils.kourier.imap.protocol.command.ImapCommand
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate

private const val YEAR: Int = 2026
private const val MONTH: Int = 11
private const val DAY: Int = 2
private const val SIZE: Long = 1024L
private const val UID: Long = 7L
private val date: LocalDate = LocalDate(year = YEAR, month = MONTH, day = DAY)

private fun encoded(block: ImapSearchBuilder.() -> Unit): String {
    val command = ImapCommand("SEARCH", SearchEncoding.encode(searchOf(block)))
    val chunks = CommandEncoding(isLiteralPlus = true).encode("K", command).chunks
    val line = chunks.single().decodeToString()
    return line.removePrefix("K SEARCH ").removeSuffix("\r\n")
}

class SearchEncodingTest : FunSpec({
    context("flags") {
        test("use the keywords of system flags") {
            encoded { seen() } shouldBe "SEEN"
            encoded { unseen() } shouldBe "UNSEEN"
            encoded { flagged() } shouldBe "FLAGGED"
            encoded { unflagged() } shouldBe "UNFLAGGED"
            encoded { flag(ImapFlag.ANSWERED) } shouldBe "ANSWERED"
            encoded { noFlag(ImapFlag.DELETED) } shouldBe "UNDELETED"
            encoded { flag(ImapFlag.DRAFT) } shouldBe "DRAFT"
        }

        test("search keywords by name") {
            encoded { flag(ImapFlag("Escalated")) } shouldBe "KEYWORD Escalated"
            encoded { noFlag(ImapFlag("Escalated")) } shouldBe "UNKEYWORD Escalated"
        }
    }

    context("texts") {
        test("quote ascii texts") {
            encoded {
                from("a")
                to("b")
                cc("c")
                bcc("d")
                subject("e")
                body("f")
                text("g")
                header(name = "X-Rack", text = "R12")
            } shouldBe
                """FROM "a" TO "b" CC "c" BCC "d" SUBJECT "e" BODY "f" TEXT "g" HEADER "X-Rack" "R12""""
        }

        test("announce utf-8 for texts beyond ascii") {
            encoded { subject("Störung") } shouldBe "CHARSET UTF-8 SUBJECT {8+}\r\nStörung"
            encoded {
                not {
                    header(
                        name = "X-Grüße",
                        text = "a",
                    )
                }
            } shouldBe crlf("CHARSET UTF-8 NOT HEADER {9+}", """X-Grüße "a"""")
        }
    }

    context("dates and sizes") {
        test("compare the received and the sent date") {
            encoded {
                since(date)
                before(date)
                on(date)
                sentSince(date)
                sentBefore(date)
            } shouldBe "SINCE 2-Nov-2026 BEFORE 2-Nov-2026 ON 2-Nov-2026 SENTSINCE 2-Nov-2026 SENTBEFORE 2-Nov-2026"
        }

        test("compare the size") {
            encoded {
                larger(DataSize(SIZE))
                smaller(DataSize(SIZE))
            } shouldBe "LARGER 1024 SMALLER 1024"
        }
    }

    context("structure") {
        test("searches everything without criteria") {
            encoded { } shouldBe "ALL"
            SearchEncoding.encode(ImapSearch.And(emptyList())).size shouldBe 1
        }

        test("finds nothing for an empty uid set") {
            encoded { uids(emptyList()) } shouldBe "NOT ALL"
            encoded { uids(listOf(ImapUid(UID))) } shouldBe "UID 7"
        }

        test("groups nested criteria") {
            encoded {
                or(left = {
                    seen()
                    flagged()
                }, right = { subject("x") })
            } shouldBe "OR (SEEN FLAGGED) SUBJECT \"x\""
            encoded { not { seen() } } shouldBe "NOT SEEN"
        }

        test("groups a nested conjunction at the top") {
            val nested = ImapSearch.And(listOf(ImapSearch.And(listOf(ImapSearch.All))))

            SearchEncoding.encode(nested).size shouldBe 1
        }

        test("searches with the received and sent relations of all kinds") {
            SearchEncoding.encode(ImapSearch.Sent(ImapDateRelation.On, date)).size shouldBe 2
        }
    }
})
