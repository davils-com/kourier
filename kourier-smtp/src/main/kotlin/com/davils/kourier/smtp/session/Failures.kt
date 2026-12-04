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

package com.davils.kourier.smtp.session

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.transport.MailProtocolException
import com.davils.kourier.core.transport.TlsException
import com.davils.kourier.smtp.outcome.SmtpFailure
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.reflect.KClass

internal object Failures {
    private val classified: List<Pair<KClass<out IOException>, (String) -> SmtpFailure>> = listOf(
        MailProtocolException::class to SmtpFailure::ProtocolViolation,
        SocketTimeoutException::class to SmtpFailure::TimedOut,
    )

    fun connecting(failure: IOException): SmtpFailure = classified(failure, SmtpFailure::ConnectionFailed)

    fun during(failure: IOException): SmtpFailure = classified(failure, SmtpFailure::ConnectionLost)

    fun reasonOf(failure: Throwable): String = failure.message ?: failure::class.java.simpleName

    private fun classified(failure: IOException, fallback: (String) -> SmtpFailure): SmtpFailure {
        if (failure is TlsException) return SmtpFailure.TlsFailed(failure.failure)
        val match = classified.firstNotNullOfOrNull { (type, factory) -> factory.takeIf { type.isInstance(failure) } }
        val factory = match ?: fallback
        return factory(reasonOf(failure))
    }
}
