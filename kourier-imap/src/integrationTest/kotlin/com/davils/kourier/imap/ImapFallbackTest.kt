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

package com.davils.kourier.imap

import com.davils.kourier.imap.fixture.DovecotMode
import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.freshMailbox
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.fixture.uniqueName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import com.davils.kourier.imap.protocol.ImapResponseCode
import com.davils.kourier.testing.imap.testImapMessage
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class ImapFallbackTest : FunSpec({
    val minimal = dovecot(DovecotMode.Minimal)

    val bare = dovecot(DovecotMode.Bare)

    context("a server without literal+, sasl-ir and move").config(enabledIf = { isDockerAvailable }) {
        test("takes synchronizing literals and moves through copy and expunge") {
            imap(minimal.implicit()) { client ->
                val source = client.freshMailbox("Quelle Größe")
                val target = client.freshMailbox("Ziel")
                source.append(testImapMessage { subject = "Wartung" }).shouldBeInstanceOf<ImapResult.Success<*>>()
                val all = source.search { subject("Wartung") }.valueOrNull.shouldNotBeNull()

                val moved = source.move(all, target.name).valueOrNull.shouldNotBeNull()

                moved.target?.uids.orEmpty() shouldHaveSize 1
                source.status().valueOrNull?.messages shouldBe 0L
                target.status().valueOrNull?.messages shouldBe 1L
            }
        }
    }

    context("a server without uidplus that only takes login").config(enabledIf = { isDockerAvailable }) {
        test("logs in through sasl login and refuses what needs uidplus") {
            imap(bare.implicit()) { client ->
                val source = client.freshMailbox()
                val target = client.freshMailbox()
                source.append(testImapMessage())
                val all = source.search { }.valueOrNull.shouldNotBeNull()

                val moved = source.move(all, target.name).shouldBeInstanceOf<ImapResult.Rejected>()
                val deleted = source.delete(all).shouldBeInstanceOf<ImapResult.Rejected>()
                val copied = source.copy(all, target.name).valueOrNull.shouldNotBeNull()

                moved.failure shouldBe ImapFailure.ExtensionUnavailable("MOVE")
                deleted.failure shouldBe ImapFailure.ExtensionUnavailable("UIDPLUS")
                copied.target?.uids.orEmpty() shouldHaveSize 1
            }
        }

        test("reports a mailbox that does not exist when appending") {
            imap(bare.implicit()) { client ->
                val missing = client.mailbox(uniqueName("missing"))

                val result = missing.append(testImapMessage()).shouldBeInstanceOf<ImapResult.Rejected>()

                result.failure.shouldBeInstanceOf<ImapFailure.MailboxNotFound>()
                ImapResponseCode.TRY_CREATE shouldBe "TRYCREATE"
            }
        }
    }
})
