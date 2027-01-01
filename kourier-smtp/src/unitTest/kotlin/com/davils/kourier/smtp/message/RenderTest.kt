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

package com.davils.kourier.smtp.message

import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.testing.TestClock
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.smtp.fixture.FIXED_INSTANT
import com.davils.kourier.testing.imap.InMemoryImapClient
import com.davils.kourier.testing.smtp.TestMails
import com.davils.kourier.testing.smtp.testMail
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

private const val ID: String = "copy@example.com"
private const val HIDDEN: String = "audit@example.com"

class RenderTest : FunSpec({
    test("a rendered mail reads like the one that was sent and hides its blind copies") {
        val mail = testMail {
            messageId = ID
            bcc(HIDDEN)
        }
        val rendered = mail.render(TestClock(FIXED_INSTANT))
        val mailbox = InMemoryImapClient().mailbox(ImapMailboxName.INBOX)
        val appended = mailbox.append(rendered).valueOrNull.shouldNotBeNull()
        val read = mailbox.message(appended.ref.shouldNotBeNull()).valueOrNull.shouldNotBeNull()
        read.messageId shouldBe ID
        read.date shouldBe FIXED_INSTANT
        read.subject shouldBe mail.subject
        read.to.map { recipient -> recipient.address } shouldBe listOf(TestMails.TO)
        rendered.toByteArray().decodeToString() shouldNotContain HIDDEN
    }

    test("a draft needs no recipient and remembers its blind copies") {
        val bare = renderDraft(TestClock(FIXED_INSTANT)) {
            from(TestMails.FROM)
            text = ""
        }
        bare.toByteArray().decodeToString() shouldNotContain "To:"
        val hidden = renderDraft {
            from(TestMails.FROM)
            bcc(HIDDEN)
            text = ""
        }
        hidden.toByteArray().decodeToString() shouldContain "Bcc: $HIDDEN"
    }

    test("a draft is validated like a mail in everything else") {
        val _ = shouldThrow<ValidationException> {
            renderDraft {
                from(TestMails.FROM)
                text = ""
                subject = "a\r\nBcc: $HIDDEN"
            }
        }
    }
})
