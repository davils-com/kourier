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

/**
 * Hands out the credentials of every new session, such as a password from a vault that rotates it.
 *
 * A client asks its provider each time a session authenticates and keeps nothing between two sessions, so a rotated
 * secret is used by the next session without a new client, also after the server refused the one before. A session that
 * is already authenticated stays open until its pool replaces it; the credentials of that session are not asked for
 * again.
 *
 * A provider is called on the coroutines of the client, by several of them at once, and must not block. It has the time
 * limit `timeouts.credentials` of the client, which also covers the token of [MailCredentials.OAuth2]. A provider that
 * throws, takes too long or hands out credentials that cannot be used fails the session with a transient
 * `AuthenticationUnavailable`. What it threw is contained and neither logged nor reported, since its message could
 * quote the secret; a provider that wants its failures seen reports them itself.
 *
 * Kourier copies the secret while it authenticates and wipes the copy afterwards; the provider keeps the secret it
 * handed out and decides when to destroy it.
 *
 * @since 2.1.0
 */
public fun interface CredentialsProvider {
    /**
     * The credentials to authenticate with now.
     *
     * @return the credentials.
     * @since 2.1.0
     */
    public suspend fun credentials(): MailCredentials

    /**
     * Providers of fixed credentials.
     *
     * @since 2.1.0
     */
    public companion object {
        /**
         * A provider that always hands out [credentials].
         *
         * @param credentials the credentials.
         * @return the provider.
         * @since 2.1.0
         */
        public fun of(credentials: MailCredentials): CredentialsProvider = CredentialsProvider { credentials }
    }
}
