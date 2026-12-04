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

package com.davils.kourier.imap.mailbox

/**
 * The special uses of mailboxes of RFC 6154.
 *
 * @property attribute the attribute of the LIST response, such as `\\Sent`.
 * @since 1.0.0
 */
public enum class ImapSpecialUse(public val attribute: String) {
    /**
     * A virtual mailbox of every message.
     *
     * @since 1.0.0
     */
    All("\\All"),

    /**
     * The archive.
     *
     * @since 1.0.0
     */
    Archive("\\Archive"),

    /**
     * The drafts.
     *
     * @since 1.0.0
     */
    Drafts("\\Drafts"),

    /**
     * A virtual mailbox of the flagged messages.
     *
     * @since 1.0.0
     */
    Flagged("\\Flagged"),

    /**
     * The junk mail.
     *
     * @since 1.0.0
     */
    Junk("\\Junk"),

    /**
     * The sent mail.
     *
     * @since 1.0.0
     */
    Sent("\\Sent"),

    /**
     * The trash.
     *
     * @since 1.0.0
     */
    Trash("\\Trash"),
}
