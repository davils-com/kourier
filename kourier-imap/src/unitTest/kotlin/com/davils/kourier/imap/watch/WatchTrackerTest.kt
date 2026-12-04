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

import com.davils.kourier.imap.message.ImapMessageRef
import com.davils.kourier.imap.message.ImapMessageSet
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.watch.fixture.uid
import com.davils.kourier.imap.watch.fixture.uids
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private const val VALIDITY: Long = 9L
private const val OTHER: Long = 10L
private const val SECOND: Long = 2L
private const val OUTSIDE: Long = 5L

private val validity: ImapUidValidity = ImapUidValidity(VALIDITY)

private fun trackerOf(set: String): WatchTracker {
    val tracker = WatchTracker()
    tracker.reset(validity, uids(set))
    return tracker
}

class WatchTrackerTest : FunSpec({
    context("a tracker without a snapshot") {
        test("has no messages to name") {
            val tracker = WatchTracker()

            tracker.refAt(1).shouldBeNull()
            tracker.size shouldBe 0
        }
    }

    context("the first snapshot") {
        test("reports nothing") {
            val tracker = WatchTracker()

            tracker.reset(validity, uids("1,2")).shouldBeEmpty()
        }
    }

    context("a later snapshot") {
        test("reports what was expunged and what arrived meanwhile") {
            val tracker = trackerOf("1,2,3")

            tracker.reset(validity, uids("2,3,4")) shouldContainExactly listOf(
                ImapChange.Expunged(ImapMessageSet(validity, uids("1"))),
                ImapChange.Arrived(ImapMessageSet(validity, uids("4"))),
            )
            tracker.reset(validity, uids("2,3,4")).shouldBeEmpty()
        }

        test("reports a changed uid validity") {
            val tracker = trackerOf("1")

            tracker.reset(ImapUidValidity(OTHER), uids("1")) shouldContainExactly
                listOf(ImapChange.Invalidated(ImapUidValidity(OTHER)))
        }
    }

    context("sequence numbers") {
        test("map to uids and shift after an expunge") {
            val tracker = trackerOf("1,2,3")

            tracker.expunge(SECOND) shouldBe uid("2")
            tracker.refAt(SECOND) shouldBe ImapMessageRef(validity, uid("3"))
            tracker.size shouldBe 2
            tracker.expunge(OUTSIDE).shouldBeNull()
            tracker.expunge(0).shouldBeNull()
            tracker.refAt(OUTSIDE).shouldBeNull()
        }

        test("grow by arrivals they do not know yet") {
            val tracker = trackerOf("1")

            tracker.arrive(uids("1,2")) shouldBe ImapChange.Arrived(ImapMessageSet(validity, uids("2")))
            tracker.arrive(uids("2")).shouldBeNull()
        }
    }
})
