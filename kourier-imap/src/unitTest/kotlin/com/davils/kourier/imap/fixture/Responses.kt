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

package com.davils.kourier.imap.fixture

import com.davils.kourier.imap.protocol.response.RawResponse
import com.davils.kourier.imap.protocol.response.ResponseParser
import com.davils.kourier.imap.protocol.response.ServerResponse

private const val MAX_DEPTH: Int = 8

internal fun parsed(text: String, maxDepth: Int = MAX_DEPTH): ServerResponse = ResponseParser(
    maxDepth,
).parse(RawResponse.of(text))

internal fun parsedWith(lines: List<String>, literals: List<String>): ServerResponse {
    val raw = RawResponse(
        lines = lines.map(String::encodeToByteArray),
        literals = literals.map(String::encodeToByteArray),
    )
    return ResponseParser(MAX_DEPTH).parse(raw)
}
