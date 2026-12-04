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

import com.davils.kourier.imap.fixture.dovecot
import com.davils.kourier.imap.fixture.imap
import com.davils.kourier.imap.fixture.isDockerAvailable
import com.davils.kourier.imap.fixture.names
import com.davils.kourier.imap.fixture.uniqueName
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.mailbox.ImapSpecialUse
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.outcome.ImapResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class ImapMailboxesTest : FunSpec({
    val dovecot = dovecot()

    context("listing").config(enabledIf = { isDockerAvailable }) {
        test("names the inbox and the special use of the folders") {
            val mailboxes = imap(dovecot.implicit()) { client -> client.mailboxes() }

            val listed = mailboxes.valueOrNull.shouldNotBeNull()
            listed.map { info -> info.name } shouldContain ImapMailboxName.INBOX
            val sent = listed.first { info -> info.name == ImapMailboxName("Sent") }
            sent.specialUse shouldBe ImapSpecialUse.Sent
            listed.first { info -> info.name == ImapMailboxName.INBOX }.isSelectable shouldBe true
        }
    }

    context("changing mailboxes").config(enabledIf = { isDockerAvailable }) {
        test("creates, renames and deletes a mailbox with umlauts in its name") {
            val created = uniqueName("Störungen März")
            val renamed = uniqueName("Ärger & Ölwechsel")

            imap(dovecot.implicit()) { client ->
                client.create(created).shouldBeInstanceOf<ImapResult.Success<Unit>>()
                client.names() shouldContain created
                client.rename(from = created, to = renamed).shouldBeInstanceOf<ImapResult.Success<Unit>>()
                val names = client.names()
                names shouldContain renamed
                names shouldNotContain created
                client.delete(renamed).shouldBeInstanceOf<ImapResult.Success<Unit>>()
            }
        }

        test("reports a mailbox that already exists or does not exist") {
            val name = uniqueName("twice")

            imap(dovecot.implicit()) { client ->
                client.create(name)
                val again = client.create(name).shouldBeInstanceOf<ImapResult.Rejected>()
                again.failure shouldBe ImapFailure.MailboxExists(name)
                val missing = client.delete(uniqueName("missing")).shouldBeInstanceOf<ImapResult.Rejected>()
                missing.failure.shouldBeInstanceOf<ImapFailure.MailboxNotFound>()
            }
        }

        test("reads the status of a mailbox") {
            imap(dovecot.implicit()) { client ->
                val name = uniqueName("status")
                client.create(name)
                val mailbox = client.mailbox(name)
                val status = mailbox.status().valueOrNull.shouldNotBeNull()
                status.messages shouldBe 0L
                status.unseen shouldBe 0L
                status.name shouldBe name
            }
        }
    }
})
