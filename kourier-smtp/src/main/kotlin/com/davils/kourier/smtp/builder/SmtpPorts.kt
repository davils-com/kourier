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

package com.davils.kourier.smtp.builder

import com.davils.konnect.core.port.Port
import com.davils.kourier.core.security.MailSecurity

internal object SmtpPorts {
    private const val SUBMISSION: Int = 587
    private const val SUBMISSIONS: Int = 465
    private const val RELAY: Int = 25

    fun defaultOf(security: MailSecurity): Port = when (security) {
        MailSecurity.StartTls -> Port(SUBMISSION)
        MailSecurity.Implicit -> Port(SUBMISSIONS)
        MailSecurity.None -> Port(RELAY)
    }
}
