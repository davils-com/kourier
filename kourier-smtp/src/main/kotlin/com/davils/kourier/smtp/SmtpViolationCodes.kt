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

package com.davils.kourier.smtp

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The violation codes the SMTP client reports when its configuration is invalid; every code starts with
 * `kourier.smtp.`.
 *
 * @since 1.0.0
 */
public object SmtpViolationCodes {
    /**
     * The name of the client is not a valid instance name.
     *
     * @since 1.0.0
     */
    public val INVALID_NAME: ViolationCode = ViolationCode("kourier.smtp.invalid-name")

    /**
     * The host is no host name or IP address.
     *
     * @since 1.0.0
     */
    public val INVALID_HOST: ViolationCode = ViolationCode("kourier.smtp.invalid-host")

    /**
     * The name sent with EHLO is no host name.
     *
     * @since 1.0.0
     */
    public val INVALID_HELO_NAME: ViolationCode = ViolationCode("kourier.smtp.invalid-helo-name")

    /**
     * A warning: the connection is not encrypted.
     *
     * @since 1.0.0
     */
    public val PLAINTEXT: ViolationCode = ViolationCode("kourier.smtp.plaintext")

    /**
     * The connection needs TLS but no TLS context was set.
     *
     * @since 1.0.0
     */
    public val MISSING_TLS: ViolationCode = ViolationCode("kourier.smtp.missing-tls")

    /**
     * The credentials cannot be used, such as a blank user name or password.
     *
     * @since 1.0.0
     */
    public val INVALID_CREDENTIALS: ViolationCode = ViolationCode("kourier.smtp.invalid-credentials")

    /**
     * Both fixed credentials and a provider of credentials were set.
     *
     * @since 2.1.0
     */
    public val AMBIGUOUS_CREDENTIALS: ViolationCode =
        ViolationCode("kourier.smtp.ambiguous-credentials")

    /**
     * The credentials would be sent without TLS.
     *
     * @since 1.0.0
     */
    public val INSECURE_CREDENTIALS: ViolationCode =
        ViolationCode("kourier.smtp.insecure-credentials")

    /**
     * The pool holds fewer than one session.
     *
     * @since 1.0.0
     */
    public val INVALID_POOL_SIZE: ViolationCode = ViolationCode("kourier.smtp.invalid-pool-size")

    /**
     * A session would send fewer than one mail.
     *
     * @since 1.0.0
     */
    public val INVALID_MESSAGES_PER_SESSION: ViolationCode =
        ViolationCode("kourier.smtp.invalid-messages-per-session")

    /**
     * A timeout or interval is not positive.
     *
     * @since 1.0.0
     */
    public val INVALID_DURATION: ViolationCode = ViolationCode("kourier.smtp.invalid-duration")
}
