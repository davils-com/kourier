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

package com.davils.kourier.imap.session

import com.davils.kourier.imap.outcome.ImapFailure
import com.davils.kourier.imap.protocol.Capabilities
import com.davils.kourier.imap.protocol.ImapProtocolException
import com.davils.kourier.imap.protocol.ImapStatus
import com.davils.kourier.imap.protocol.response.ServerResponse

internal object Greetings {
    fun of(response: ServerResponse): Greeting {
        if (response !is ServerResponse.Status) throw ImapProtocolException("The server sent no greeting")
        val greeting = response.response
        if (greeting.status == ImapStatus.Bye) return Greeting.Refused(ImapFailure.ServiceUnavailable(greeting))
        return Greeting.Accepted(Capabilities.ofCode(greeting), greeting.status == ImapStatus.PreAuth)
    }
}
