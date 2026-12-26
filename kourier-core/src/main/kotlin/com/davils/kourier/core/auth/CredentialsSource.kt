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

package com.davils.kourier.core.auth

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.outcome.Outcome
import com.davils.krypt.core.SecretText
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration

/**
 * Asks a [CredentialsProvider] for the credentials of one session within a time limit, contains its failures and lends
 * a copy of the secret that is wiped afterwards, so the owner may destroy the original at any time.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @param provider the provider.
 * @param timeout how long the provider may take, the token of [MailCredentials.OAuth2] included.
 * @since 2.1.0
 */
@DavilsInternal
public class CredentialsSource(private val provider: CredentialsProvider, private val timeout: Duration) {
    /**
     * Asks the provider and runs [block] with the credentials; what [block] throws is thrown on.
     *
     * @param T the type of the result.
     * @param block authenticates with the credentials, which it must not keep.
     * @return the result of [block], or why there were no credentials.
     * @throws kotlinx.coroutines.CancellationException if the calling coroutine is cancelled.
     * @since 2.1.0
     */
    public suspend fun <T> lend(block: suspend (MailCredentials) -> T): Outcome<T, CredentialsFailure> =
        when (val fetched = fetched()) {
            is Outcome.Success -> Outcome.Success(lent(fetched.value, block))
            is Outcome.Failure -> fetched
        }

    private suspend fun fetched(): Outcome<Lease, CredentialsFailure> {
        val result = attempted { withTimeoutOrNull(timeout) { leased(provider.credentials()) } }
        return result.fold(
            onSuccess = { lease -> lease ?: Outcome.Failure(CredentialsFailure.TimedOut) },
            onFailure = { Outcome.Failure(CredentialsFailure.Unavailable) },
        )
    }

    private suspend fun leased(credentials: MailCredentials): Outcome<Lease, CredentialsFailure> {
        val secret = when (credentials) {
            is MailCredentials.Password -> credentials.password
            is MailCredentials.OAuth2 -> credentials.token()
        }
        val isUsable = isUsableName(credentials.username) && isUsableSecret(secret)
        if (!isUsable) return Outcome.Failure(CredentialsFailure.Unusable)
        return Outcome.Success(Lease(credentials, secret.reveal(SecretText::copyOf)))
    }

    private suspend fun <T> lent(lease: Lease, block: suspend (MailCredentials) -> T): T = lease.secret.use { copy ->
        val credentials = when (val given = lease.credentials) {
            is MailCredentials.Password -> MailCredentials.Password(given.username, copy)
            is MailCredentials.OAuth2 -> MailCredentials.OAuth2(given.username) { copy }
        }
        block(credentials)
    }

    private class Lease(val credentials: MailCredentials, val secret: SecretText)

    /**
     * Creates the source of a client.
     *
     * @since 2.1.0
     */
    public companion object {
        /**
         * Returns the source for the credentials of a configuration, of which at most one is set.
         *
         * @param credentials the fixed credentials, or null.
         * @param provider the provider, or null.
         * @param timeout how long the provider may take.
         * @return the source, or null for a client without credentials.
         * @since 2.1.0
         */
        public fun ofOrNull(
            credentials: MailCredentials?,
            provider: CredentialsProvider?,
            timeout: Duration,
        ): CredentialsSource? {
            val asked = provider ?: credentials?.let { fixed -> CredentialsProvider.of(fixed) } ?: return null
            return CredentialsSource(asked, timeout)
        }
    }
}
