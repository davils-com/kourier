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

/**
 * Why a session got no credentials it could authenticate with.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @property reason what went wrong, in constant text.
 * @since 2.1.0
 */
@DavilsInternal
public enum class CredentialsFailure(public val reason: String) {
    /**
     * The provider threw.
     *
     * @since 2.1.0
     */
    Unavailable("the credentials could not be fetched"),

    /**
     * The provider took longer than its time limit.
     *
     * @since 2.1.0
     */
    TimedOut("the credentials were not fetched in time"),

    /**
     * The user name is not a single line, or the secret is blank or destroyed.
     *
     * @since 2.1.0
     */
    Unusable("the fetched credentials cannot be used"),
}
