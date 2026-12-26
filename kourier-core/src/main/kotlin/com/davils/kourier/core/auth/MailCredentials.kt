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

import com.davils.krypt.core.SecretText

/**
 * What a mail client authenticates with. A client takes fixed credentials, or a [CredentialsProvider] that hands them
 * out for every new session, such as when a password is rotated while the client runs.
 *
 * Credentials are never sent over a connection without TLS: a client that is configured with credentials and
 * [com.davils.kourier.core.security.MailSecurity.None] is refused when it is built. The secrets are never logged,
 * never rendered by `toString` and never destroyed by Kourier; their owner decides when to destroy them.
 *
 * @since 1.0.0
 */
public sealed interface MailCredentials {
    /**
     * The user name, a single line that is not blank.
     *
     * @since 1.0.0
     */
    public val username: String

    /**
     * A user name and a password, sent with SASL PLAIN of RFC 4616 or with LOGIN.
     *
     * @property username the user name.
     * @property password the password; it must not be empty or destroyed.
     * @since 1.0.0
     */
    public class Password(override val username: String, public val password: SecretText) : MailCredentials {
        /**
         * Renders the user name and masks the password.
         *
         * @return the rendered credentials.
         * @since 1.0.0
         */
        override fun toString(): String = "Password(username=$username, password=$MASK)"
    }

    /**
     * A user name and an OAuth 2.0 bearer token, sent with XOAUTH2.
     *
     * @property username the user name.
     * @property token returns a current token each time a session authenticates, so a token can be refreshed; it has
     *   the time limit and the failures of a [CredentialsProvider].
     * @since 1.0.0
     */
    public class OAuth2(override val username: String, public val token: suspend () -> SecretText) : MailCredentials {
        /**
         * Renders the user name and masks the token.
         *
         * @return the rendered credentials.
         * @since 1.0.0
         */
        override fun toString(): String = "OAuth2(username=$username, token=$MASK)"
    }

    /**
     * Holds the mask that stands for a secret.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The text that stands for a secret wherever credentials are rendered.
         *
         * @since 1.0.0
         */
        public const val MASK: String = "****"
    }
}
