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

package com.davils.kourier.imap.watch

import com.davils.kourier.imap.fixture.parsed
import com.davils.kourier.imap.message.ImapFlag
import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.protocol.ImapClosedException
import com.davils.kourier.imap.watch.fixture.uid
import com.davils.kourier.imap.watch.fixture.uids
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val VALIDITY: Long = 5L
private const val KNOWN: Int = 3
private const val EXISTS: Long = 4L
private const val TOTAL: Long = 5L
private val validity: ImapUidValidity = ImapUidValidity(VALIDITY)

private fun tracked(): WatchTracker {
    val tracker = WatchTracker()
    tracker.reset(validity, uids("1,2,3"))
    return tracker
}

class WatchChangesTest : FunSpec({
    context("untagged responses") {
        test("become expunges first and flag changes in order") {
            val tracker = tracked()

            val update = WatchChanges.of(
                listOf(
                    parsed("* 3 FETCH (FLAGS (\\Seen))"),
                    parsed("* 1 EXPUNGE"),
                    parsed("* 9 EXPUNGE"),
                    parsed("* 1 FETCH (UID 2)"),
                    parsed("* 7 FETCH (FLAGS ())"),
                    parsed("* 4 EXISTS"),
                    parsed("* 4 RECENT"),
                    parsed("* OK still here"),
                ),
                tracker,
            )

            update.changes shouldContainExactly listOf(
                ImapChange.Expunged(ImapMessageSet(validity, uids("1"))),
                ImapChange.FlagsChanged(ImapMessageRef(validity, uid("3")), setOf(ImapFlag.SEEN)),
            )
            update.exists shouldBe EXISTS
        }

        test("end the watch when the server says goodbye") {
            shouldThrow<ImapClosedException> { WatchChanges.of(listOf(parsed("* BYE shutting down")), tracked()) }
        }

        test("may report nothing") {
            WatchChanges.of(emptyList(), tracked()).changes.shouldBeEmpty()
        }
    }

    context("arrivals") {
        test("are the messages beyond the known ones") {
            val update = WatchUpdate(emptyList(), TOTAL)
            val unknown = WatchUpdate(emptyList(), null)

            update.arrivalsAfter(KNOWN) shouldBe EXISTS..TOTAL
            update.arrivalsAfter(TOTAL.toInt()).shouldBeNull()
            unknown.arrivalsAfter(KNOWN).shouldBeNull()
        }
    }
})
