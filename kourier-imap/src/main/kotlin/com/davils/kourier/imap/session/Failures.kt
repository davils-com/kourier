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

package com.davils.kourier.imap.session

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.transport.MailProtocolException
import com.davils.kourier.core.transport.TlsException
import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.ImapTooLargeException
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.reflect.KClass

internal object Failures {
    private val classified: List<Pair<KClass<out IOException>, (String) -> ImapFailure>> = listOf(
        MailProtocolException::class to ImapFailure::ProtocolViolation,
        SocketTimeoutException::class to ImapFailure::TimedOut,
    )

    fun connecting(failure: IOException): ImapFailure = classified(failure, ImapFailure::ConnectionFailed)

    fun during(failure: IOException): ImapFailure = classified(failure, ImapFailure::ConnectionLost)

    fun ofOperation(failure: IOException, isMutationPending: Boolean): ImapFailure {
        val classified = during(failure)
        if (!isMutationPending || classified is ImapFailure.MessageTooLarge) return classified
        return ImapFailure.Ambiguous("the change may have been applied: ${reasonOf(failure)}")
    }

    fun reasonOf(failure: Throwable): String = failure.message ?: failure::class.java.simpleName

    private fun classified(failure: IOException, fallback: (String) -> ImapFailure): ImapFailure {
        val typed = typedOrNull(failure)
        if (typed != null) return typed
        val match = classified.firstNotNullOfOrNull { (type, factory) -> factory.takeIf { type.isInstance(failure) } }
        val factory = match ?: fallback
        return factory(reasonOf(failure))
    }

    private fun typedOrNull(failure: IOException): ImapFailure? {
        if (failure is ImapTooLargeException) {
            return ImapFailure.MessageTooLarge(
                size = failure.size,
                limit = failure.limit,
            )
        }
        val tls = failure as? TlsException
        return tls?.let { refused -> ImapFailure.TlsFailed(refused.failure) }
    }
}
