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

package com.davils.kourier.imap.session

import com.davils.kourier.imap.codec.ModifiedUtf7
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.Capabilities
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.IdleStart
import com.davils.kourier.imap.protocol.ImapConversation
import com.davils.kourier.imap.protocol.command.ImapArgument
import com.davils.kourier.imap.protocol.command.ImapCommand
import com.davils.kourier.imap.protocol.response.ServerResponse
import com.davils.kourier.imap.protocol.response.isBye
import java.io.IOException
import kotlin.time.Duration

internal class ImapSession(private val conversation: ImapConversation, val capabilities: Capabilities) {
    var selection: Selection? = null
        private set

    var isMutationPending: Boolean = false
        private set

    var isUsable: Boolean = true
        private set

    fun begin() {
        isMutationPending = false
    }

    suspend fun execute(command: ImapCommand, isMutation: Boolean = false): CommandResult {
        if (isMutation) isMutationPending = true
        val result = conversation.execute(command)
        observe(result.untagged)
        return result
    }

    suspend fun select(mailbox: ImapMailboxName): SelectOutcome {
        val current = selection
        if (current?.mailbox == mailbox) return SelectOutcome.Selected(current)
        return selected(mailbox)
    }

    private suspend fun selected(mailbox: ImapMailboxName): SelectOutcome {
        selection = null
        val result = execute(ImapCommand.of(SELECT, nameOf(mailbox)))
        if (!result.isSuccess) return SelectOutcome.Refused(Rejections.of(result.completion, mailbox))
        val selected = Selections.of(mailbox, result)
        selection = selected
        return SelectOutcome.Selected(selected)
    }

    suspend fun release(mailbox: ImapMailboxName) {
        if (selection?.mailbox != mailbox) return
        if (capabilities.isUnselectOffered) execute(ImapCommand(UNSELECT))
        selection = null
    }

    suspend fun startIdle(): IdleStart = conversation.startIdle()

    suspend fun awaitIdle(timeout: Duration): ServerResponse? = conversation.awaitIdle(timeout)

    suspend fun stopIdle(idling: IdleStart.Idling): CommandResult = conversation.stopIdle(idling)

    suspend fun probe(): Boolean = check() == null

    suspend fun check(): ImapFailure? = try {
        val result = execute(ImapCommand(NOOP))
        ImapFailure.ServiceUnavailable(result.completion).takeUnless { result.isSuccess && isUsable }
    } catch (failure: IOException) {
        Failures.during(failure)
    }

    suspend fun logout() {
        try {
            conversation.execute(ImapCommand(LOGOUT))
        } catch (_: IOException) {
            isUsable = false
        }
        close()
    }

    fun close() {
        isUsable = false
        conversation.close()
    }

    private fun observe(untagged: List<ServerResponse>) {
        if (untagged.any { response -> response.isBye() }) isUsable = false
    }

    companion object {
        private const val SELECT: String = "SELECT"
        private const val UNSELECT: String = "UNSELECT"
        private const val NOOP: String = "NOOP"
        private const val LOGOUT: String = "LOGOUT"

        fun nameOf(mailbox: ImapMailboxName): ImapArgument = ImapArgument.Text(ModifiedUtf7.encode(mailbox.value))
    }
}
