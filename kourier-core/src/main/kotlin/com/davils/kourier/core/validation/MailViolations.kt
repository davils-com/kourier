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

package com.davils.kourier.core.validation

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The violation codes a Kourier module reports for the checks of the core.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @property invalidHost the code of a host that is no host name or IP address.
 * @property missingTls the code of a TLS context that is missing.
 * @property invalidCredentials the code of credentials that cannot be used.
 * @property insecureCredentials the code of credentials that would be sent without TLS.
 * @since 1.0.0
 */
@DavilsInternal
public class MailViolations(
    public val invalidHost: ViolationCode,
    public val missingTls: ViolationCode,
    public val invalidCredentials: ViolationCode,
    public val insecureCredentials: ViolationCode,
)
