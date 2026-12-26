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

import com.davils.kourier.smtp.mime.AddressPaths
import com.davils.kourier.smtp.mime.RenderedMail
import com.davils.kourier.smtp.outcome.SmtpFailure
import com.davils.kourier.smtp.outcome.SmtpRecipientRejection
import com.davils.kourier.smtp.protocol.Capabilities
import com.davils.kourier.smtp.protocol.DotStuffing
import com.davils.kourier.smtp.protocol.SmtpConversation
import com.davils.kourier.smtp.protocol.SmtpReply
import java.io.IOException
import kotlin.time.Duration

internal class SmtpSession(
    private val conversation: SmtpConversation,
    private val capabilities: Capabilities,
    private val dataTimeout: Duration,
) {
    suspend fun deliver(mail: RenderedMail): DeliveryOutcome {
        val refusal = refusalOf(mail)
        if (refusal != null) return DeliveryOutcome.Failed(refusal, isSessionUsable = true)
        return try {
            transaction(mail)
        } catch (failure: IOException) {
            DeliveryOutcome.Failed(Failures.during(failure), isSessionUsable = false)
        }
    }

    suspend fun probe(): Boolean = check() == null

    suspend fun check(): SmtpFailure? = try {
        val reply = conversation.command(NOOP)
        SmtpFailure.ServiceUnavailable(reply).takeUnless { reply.isSuccess }
    } catch (failure: IOException) {
        Failures.during(failure)
    }

    suspend fun quit() {
        isSuccessful(QUIT)
        conversation.close()
    }

    fun close() {
        conversation.close()
    }

    private fun refusalOf(mail: RenderedMail): SmtpFailure? {
        if (mail.isInternational && !capabilities.isSmtpUtf8Offered) return SmtpFailure.InternationalUnsupported
        val limit = capabilities.sizeLimit ?: Long.MAX_VALUE
        return SmtpFailure.MessageTooLarge(mail.size, limit).takeIf { mail.size > limit }
    }

    private suspend fun transaction(mail: RenderedMail): DeliveryOutcome = when (val addressing = addressed(mail)) {
        is Addressing.Accepted -> transferred(mail, addressing)
        is Addressing.Refused -> abandoned(addressing.failure)
    }

    private suspend fun addressed(mail: RenderedMail): Addressing {
        val replies = envelope(mail)
        val sender = replies.first()
        if (!sender.isSuccess) return Addressing.Refused(SmtpFailure.SenderRejected(sender))
        val (accepted, rejected) = mail.recipients.zip(replies.drop(1)).partition { (_, reply) -> reply.isSuccess }
        val rejections = rejected.map { (recipient, reply) -> SmtpRecipientRejection(recipient, reply) }
        val addressing = Addressing.Accepted(accepted.map { (recipient, _) -> recipient }, rejections)
        return addressing.takeIf { accepted.isNotEmpty() }
            ?: Addressing.Refused(SmtpFailure.RecipientsRejected(rejections))
    }

    private suspend fun envelope(mail: RenderedMail): List<SmtpReply> {
        val recipients = mail.recipients.map { recipient ->
            "RCPT TO:<${AddressPaths.pathOf(recipient, mail.isInternational)}>"
        }
        val commands = listOf(mailCommandOf(mail)) + recipients
        if (capabilities.isPipeliningOffered) return pipelined(commands)
        return stepped(commands)
    }

    private suspend fun pipelined(commands: List<String>): List<SmtpReply> {
        conversation.send(commands)
        return commands.map { conversation.reply() }
    }

    private suspend fun stepped(commands: List<String>): List<SmtpReply> {
        val sender = conversation.command(commands.first())
        val recipients = commands.drop(1)
        val answered = recipients.takeIf { sender.isSuccess }.orEmpty()
        return listOf(sender) + answered.map { command -> conversation.command(command) }
    }

    private fun mailCommandOf(mail: RenderedMail): String {
        val parameters = listOfNotNull(
            capabilities.sizeLimit?.let { "SIZE=${mail.size}" },
            SMTPUTF8.takeIf { mail.isInternational },
            EIGHT_BIT.takeIf { mail.isInternational && capabilities.isEightBitMimeOffered },
        )
        val suffix = parameters.joinToString(separator = "") { parameter -> " $parameter" }
        return "MAIL FROM:<${mail.reversePath}>$suffix"
    }

    private suspend fun transferred(mail: RenderedMail, addressing: Addressing.Accepted): DeliveryOutcome {
        val data = conversation.command(DATA)
        if (data.code != START_DATA) return abandoned(SmtpFailure.MessageRejected(data))
        conversation.write(DotStuffing.stuffed(mail.data))
        return completed(DeliveryOutcome.Delivered(addressing.accepted, addressing.rejected))
    }

    private suspend fun completed(delivered: DeliveryOutcome.Delivered): DeliveryOutcome {
        val reply = try {
            conversation.write(DotStuffing.TERMINATOR)
            conversation.reply(dataTimeout)
        } catch (failure: IOException) {
            return ambiguous(failure)
        }
        return delivered.takeIf { reply.isSuccess }
            ?: DeliveryOutcome.Failed(SmtpFailure.MessageRejected(reply), isSessionUsable = true)
    }

    private fun ambiguous(failure: IOException): DeliveryOutcome {
        val reason = "the message may have been delivered: ${Failures.reasonOf(failure)}"
        return DeliveryOutcome.Failed(SmtpFailure.Ambiguous(reason), isSessionUsable = false)
    }

    private suspend fun abandoned(failure: SmtpFailure): DeliveryOutcome =
        DeliveryOutcome.Failed(failure, isSessionUsable = isSuccessful(RSET))

    private suspend fun isSuccessful(command: String): Boolean = try {
        conversation.command(command).isSuccess
    } catch (_: IOException) {
        false
    }

    private companion object {
        private const val START_DATA: Int = 354
        private const val DATA: String = "DATA"
        private const val NOOP: String = "NOOP"
        private const val QUIT: String = "QUIT"
        private const val RSET: String = "RSET"
        private const val SMTPUTF8: String = "SMTPUTF8"
        private const val EIGHT_BIT: String = "BODY=8BITMIME"
    }
}
