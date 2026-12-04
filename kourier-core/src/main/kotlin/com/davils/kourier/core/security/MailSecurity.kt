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

package com.davils.kourier.core.security

/**
 * How a mail client protects its connection.
 *
 * @since 1.0.0
 */
public enum class MailSecurity {
    /**
     * The connection starts in plain text and is upgraded with STARTTLS of RFC 3207 or RFC 9051 before anything else
     * is sent; a server that does not offer STARTTLS is refused.
     *
     * @since 1.0.0
     */
    StartTls,

    /**
     * The connection is TLS from its first byte, as on the submission port 465 of RFC 8314 and on the IMAPS port 993.
     *
     * @since 1.0.0
     */
    Implicit,

    /**
     * The connection stays in plain text. Credentials are never sent over it; use it only for local test servers.
     *
     * @since 1.0.0
     */
    None,
}
