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

package com.davils.kourier.imap.action

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.imap.mailbox.ImapMailboxName
import com.davils.kourier.imap.message.ImapUidValidity
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.CommandResult
import com.davils.kourier.imap.protocol.command.ImapCommand
import com.davils.kourier.imap.session.ImapSession
import com.davils.kourier.imap.session.Rejections
import com.davils.kourier.imap.session.SelectOutcome
import com.davils.kourier.imap.session.Selection

internal suspend fun <T> ImapSession.within(
    mailbox: ImapMailboxName,
    expected: ImapUidValidity?,
    block: suspend (Selection) -> ActionOutcome<T>,
): ActionOutcome<T> = when (val outcome = select(mailbox)) {
    is SelectOutcome.Refused -> ActionOutcome.Failed(outcome.failure)
    is SelectOutcome.Selected -> checked(outcome.selection, expected, block)
}

internal suspend fun <T> ImapSession.completed(
    command: ImapCommand,
    mailbox: ImapMailboxName?,
    isMutation: Boolean = false,
    block: (CommandResult) -> T,
): ActionOutcome<T> {
    val result = execute(command, isMutation)
    if (!result.isSuccess) return ActionOutcome.Failed(Rejections.of(result.completion, mailbox))
    return ActionOutcome.Done(block(result))
}

private suspend fun <T> checked(
    selection: Selection,
    expected: ImapUidValidity?,
    block: suspend (Selection) -> ActionOutcome<T>,
): ActionOutcome<T> {
    if (expected == null || expected == selection.uidValidity) return block(selection)
    return ActionOutcome.Failed(ImapFailure.UidValidityChanged(expected, selection.uidValidity))
}
