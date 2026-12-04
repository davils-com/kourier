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

package com.davils.kourier.imap.codec

import com.davils.kourier.imap.message.ImapUid
import com.davils.kourier.imap.protocol.ImapProtocolException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private fun uids(set: String): List<ImapUid> = set.split(',').map { uid -> ImapUid(uid.toLong()) }

class UidSetsTest : FunSpec({
    context("writing") {
        test("joins neighbours into ranges") {
            UidSets.of(uids("5,1,2,3,9,3,10")) shouldBe "1:3,5,9:10"
        }
    }

    context("reading") {
        test("expands ranges in either direction") {
            UidSets.parse("1:3,7,10:9") shouldBe uids("1,2,3,7,9,10")
        }

        test("refuses a set without numbers") {
            shouldThrow<ImapProtocolException> { UidSets.parse("a:b") }
        }
    }
})
