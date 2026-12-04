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

package com.davils.kourier.smtp.session

import com.davils.kourier.core.address.MailAddress
import com.davils.kourier.smtp.fixture.FakeSmtpServer
import com.davils.kourier.smtp.fixture.rendered
import com.davils.kourier.smtp.fixture.sessionOn
import com.davils.kourier.smtp.mime.RenderedMail
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.protocol.SmtpReply
import com.davils.kourier.testing.smtp.TestMails
import com.davils.kourier.testing.smtp.testMail
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.IOException

private const val INTERNATIONAL: String = "jörg@example.com"
private const val DEFAULT_SIZE: String = "SIZE 10485760"
private const val REFUSED_SENDER: String = "553 5.1.8 bad sender"
private const val RCPT: String = "RCPT"
private const val BODY: String = "BODY"
private val to = MailAddress(TestMails.TO)

private suspend fun outcomeOn(server: FakeSmtpServer, mail: RenderedMail = rendered()): DeliveryOutcome =
    sessionOn(server).deliver(mail)

private suspend fun failureOn(server: FakeSmtpServer): SmtpFailure {
    val outcome = outcomeOn(server)
    return outcome.shouldBeInstanceOf<DeliveryOutcome.Failed>().failure
}

class SmtpSessionTest : FunSpec({
    context("delivering") {
        test("pipelines the envelope and transfers the data") {
            val server = FakeSmtpServer()
            val session = sessionOn(server)
            val handshake = server.commands.size
            val mail = rendered(testMail { text = ".starts with a dot" })

            session.deliver(mail) shouldBe DeliveryOutcome.Delivered(listOf(to), emptyList())
            server.commands.drop(handshake) shouldContainExactly listOf(
                "MAIL FROM:<kourier@example.com> SIZE=${mail.size}",
                "RCPT TO:<ops@example.com>",
                "DATA",
            )
            server.messages.single() shouldContain "\r\n..starts with a dot"
        }

        test("steps through the envelope without pipelining") {
            val server = FakeSmtpServer()
            server.extensions.removeAll(listOf("PIPELINING", DEFAULT_SIZE))
            val session = sessionOn(server)
            val handshake = server.commands.size

            session.deliver(rendered()).shouldBeInstanceOf<DeliveryOutcome.Delivered>()
            server.commands.drop(handshake).first() shouldBe "MAIL FROM:<kourier@example.com>"
        }

        test("asks for utf-8 for an international mail") {
            val server = FakeSmtpServer()

            outcomeOn(server, rendered(testMail { to(INTERNATIONAL) })).shouldBeInstanceOf<DeliveryOutcome.Delivered>()
            server.commands.first { command -> command.startsWith("MAIL") } shouldContain " SMTPUTF8 BODY=8BITMIME"
            ("RCPT TO:<$INTERNATIONAL>" in server.commands) shouldBe true
        }

        test("keeps the recipients the server refused apart") {
            val server = FakeSmtpServer()
            server.reply(RCPT, "250 2.1.5 ok", "550 5.1.1 unknown user")

            val outcome = outcomeOn(server, rendered(testMail { cc("ghost@example.com") }))

            val delivered = outcome.shouldBeInstanceOf<DeliveryOutcome.Delivered>()
            delivered.accepted shouldContainExactly listOf(to)
            delivered.rejected.single().recipient shouldBe MailAddress("ghost@example.com")
        }
    }

    context("refusing before the transaction") {
        test("refuses an international mail the server cannot carry") {
            val server = FakeSmtpServer()
            server.extensions.remove("SMTPUTF8")

            outcomeOn(server, rendered(testMail { to(INTERNATIONAL) })) shouldBe
                DeliveryOutcome.Failed(SmtpFailure.InternationalUnsupported, isSessionUsable = true)
        }

        test("refuses a mail beyond the size limit") {
            val server = FakeSmtpServer()
            server.extensions.remove(DEFAULT_SIZE)
            server.extensions += "SIZE 10"
            val mail = rendered()

            outcomeOn(server, mail) shouldBe
                DeliveryOutcome.Failed(SmtpFailure.MessageTooLarge(mail.size, limit = 10), isSessionUsable = true)
        }
    }

    context("failing transactions") {
        test("resets after the sender was refused") {
            val server = FakeSmtpServer()
            server.reply("MAIL", REFUSED_SENDER)

            val outcome = outcomeOn(server)

            outcome shouldBe DeliveryOutcome.Failed(
                SmtpFailure.SenderRejected(
                    SmtpReply(SENDER_CODE, listOf("5.1.8 bad sender")),
                ),
                isSessionUsable = true,
            )
            server.commands.last() shouldBe "RSET"
        }

        test("does not address recipients after the sender was refused without pipelining") {
            val server = FakeSmtpServer()
            server.extensions.remove("PIPELINING")
            server.reply("MAIL", "451 4.3.0 try later")

            failureOn(server).shouldBeInstanceOf<SmtpFailure.SenderRejected>()
            server.commands.none { command -> command.startsWith(RCPT) } shouldBe true
        }

        test("reports when every recipient was refused") {
            val server = FakeSmtpServer()
            server.reply(RCPT, "450 4.2.1 mailbox busy")

            failureOn(server).shouldBeInstanceOf<SmtpFailure.RecipientsRejected>().isTransient shouldBe true
        }

        test("reports a refused data command") {
            val server = FakeSmtpServer()
            server.reply("DATA", "554 5.5.1 no valid recipients")

            failureOn(server).shouldBeInstanceOf<SmtpFailure.MessageRejected>()
        }

        test("reports a refused message and keeps the session") {
            val server = FakeSmtpServer()
            server.reply(BODY, "552 5.3.4 too big")

            val outcome = outcomeOn(server)

            outcome.shouldBeInstanceOf<DeliveryOutcome.Failed>().isSessionUsable shouldBe true
            outcome.failure.shouldBeInstanceOf<SmtpFailure.MessageRejected>()
        }

        test("marks the session unusable when the reset fails") {
            val server = FakeSmtpServer()
            server.reply("MAIL", REFUSED_SENDER)
            server.failures["RSET"] = IOException("reset")

            outcomeOn(server).isSessionUsable shouldBe false
        }
    }

    context("broken connections") {
        test("are lost before the message was handed over") {
            val server = FakeSmtpServer()
            server.writeFailures[BODY] = IOException("broken pipe")

            outcomeOn(server) shouldBe
                DeliveryOutcome.Failed(SmtpFailure.ConnectionLost("broken pipe"), isSessionUsable = false)
        }

        test("are ambiguous after the message was handed over") {
            val server = FakeSmtpServer()
            server.failures[BODY] = IOException("reset")

            val failure = failureOn(server)

            failure.shouldBeInstanceOf<SmtpFailure.Ambiguous>().reason shouldStartWith "the message may have been"
            failure.isTransient shouldBe false
        }
    }

    context("housekeeping") {
        test("probes, quits and closes") {
            val server = FakeSmtpServer()
            val session = sessionOn(server)

            session.probe() shouldBe true
            session.quit()
            session.close()

            server.commands.takeLast(2) shouldContainExactly listOf("NOOP", "QUIT")
            server.closings shouldBe 2
        }

        test("a failed probe means the session is gone") {
            val server = FakeSmtpServer()
            server.failures["NOOP"] = IOException("gone")

            sessionOn(server).probe() shouldBe false
        }
    }
})

private const val SENDER_CODE: Int = 553
