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

package com.davils.kourier.imap.builder

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kourier.core.validation.MailViolations
import com.davils.kourier.imap.ImapViolationCodes

internal object ImapViolations {
    val CODES: MailViolations = MailViolations(
        invalidHost = ImapViolationCodes.INVALID_HOST,
        missingTls = ImapViolationCodes.MISSING_TLS,
        invalidCredentials = ImapViolationCodes.INVALID_CREDENTIALS,
        insecureCredentials = ImapViolationCodes.INSECURE_CREDENTIALS,
    )
}
