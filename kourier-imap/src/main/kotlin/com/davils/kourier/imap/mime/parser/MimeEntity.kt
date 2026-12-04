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

package com.davils.kourier.imap.mime.parser

import com.davils.kourier.imap.mime.header.ContentField
import com.davils.kourier.imap.mime.header.MimeHead

internal class MimeEntity(val head: MimeHead, val body: ByteArray, val children: List<MimeEntity>) {
    val type: ContentField = ContentField.parse(head.value(CONTENT_TYPE)) ?: DEFAULT_TYPE

    val disposition: ContentField? = ContentField.parse(head.value(CONTENT_DISPOSITION))

    val encoding: String? get() = head.value(CONTENT_TRANSFER_ENCODING)

    val contentId: String?
        get() {
            val raw = head.value(CONTENT_ID) ?: return null
            return raw.trim().removeSurrounding(prefix = "<", suffix = ">")
        }

    val isMultipart: Boolean get() = type.value.startsWith(MULTIPART)

    companion object {
        private const val CONTENT_TYPE: String = "Content-Type"
        private const val CONTENT_DISPOSITION: String = "Content-Disposition"
        private const val CONTENT_TRANSFER_ENCODING: String = "Content-Transfer-Encoding"
        private const val CONTENT_ID: String = "Content-ID"
        private const val MULTIPART: String = "multipart/"
        private val DEFAULT_TYPE: ContentField = ContentField("text/plain", emptyMap())
    }
}
