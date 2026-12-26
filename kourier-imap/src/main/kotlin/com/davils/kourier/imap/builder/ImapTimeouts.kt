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

package com.davils.kourier.imap.builder

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Duration

/**
 * The timeouts of an IMAP client, built by [ImapTimeoutsBuilder].
 *
 * @since 1.0.0
 */
public class ImapTimeouts internal constructor(builder: ImapTimeoutsBuilder) : Validatable {
    /**
     * How long connecting and the TLS handshake may take each.
     *
     * @since 1.0.0
     */
    public val connect: Duration = builder.connect

    /**
     * How long the server may take to answer a command.
     *
     * @since 1.0.0
     */
    public val command: Duration = builder.command

    /**
     * How long the server may take to send a literal, such as a whole message.
     *
     * @since 1.0.0
     */
    public val transfer: Duration = builder.transfer

    /**
     * How long one attempt may take in all; the time limit of the default resilience policy.
     *
     * @since 1.0.0
     */
    public val attempt: Duration = builder.attempt

    /**
     * How long the provider of the credentials may take, the token of OAuth 2.0 included.
     *
     * @since 2.1.0
     */
    public val credentials: Duration = builder.credentials

    override fun ValidationScope.validate() {
        checkDuration(::connect, connect)
        checkDuration(::command, command)
        checkDuration(::transfer, transfer)
        checkDuration(::attempt, attempt)
        checkDuration(::credentials, credentials)
    }

    override fun toString(): String =
        "ImapTimeouts(connect=$connect, command=$command, transfer=$transfer, attempt=$attempt, " +
            "credentials=$credentials)"
}
