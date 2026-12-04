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

package com.davils.kourier.imap.message

import com.davils.kourier.imap.internal.orNone

/**
 * A message that was appended.
 *
 * @property ref the reference of the message, or null if the server does not report it.
 * @since 1.0.0
 */
public class ImapAppended(public val ref: ImapMessageRef?) {
    override fun equals(other: Any?): Boolean = other is ImapAppended && ref == other.ref

    override fun hashCode(): Int = ref.hashCode()

    override fun toString(): String = "ImapAppended(ref=${ref.orNone()})"
}
