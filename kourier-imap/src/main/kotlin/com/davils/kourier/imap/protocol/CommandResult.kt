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

package com.davils.kourier.imap.protocol

import com.davils.kourier.imap.protocol.response.ServerResponse

internal class CommandResult(val untagged: List<ServerResponse>, val completion: ImapResponse) {
    val isSuccess: Boolean get() = completion.isSuccess

    inline fun <reified T : ServerResponse> all(): List<T> = untagged.filterIsInstance<T>()

    fun data(name: String): List<ServerResponse.Data> = all<ServerResponse.Data>().filter { data -> data.name == name }

    fun numbered(name: String): List<ServerResponse.Numbered> =
        all<ServerResponse.Numbered>().filter { numbered -> numbered.name == name }

    fun codes(name: String): List<String> {
        val statuses = all<ServerResponse.Status>().map { status -> status.response } + completion
        return statuses.mapNotNull { response -> response.code?.takeIf { code -> code.name == name }?.text }
    }
}
