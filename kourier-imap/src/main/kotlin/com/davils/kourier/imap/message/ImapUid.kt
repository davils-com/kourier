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

/**
 * The unique identifier of a message within its mailbox and UID validity.
 *
 * @property value the UID, positive.
 * @since 1.0.0
 */
@JvmInline
public value class ImapUid(public val value: Long) : Comparable<ImapUid> {
    init {
        require(value in RANGE) { "A uid lies in $RANGE, but was $value" }
    }

    override fun compareTo(other: ImapUid): Int = value.compareTo(other.value)

    override fun toString(): String = value.toString()

    private companion object {
        private val RANGE: LongRange = 1L..0xFFFF_FFFFL
    }
}
