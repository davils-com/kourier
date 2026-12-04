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

/**
 * The status of an IMAP response.
 *
 * @since 1.0.0
 */
public enum class ImapStatus {
    /**
     * The command succeeded.
     *
     * @since 1.0.0
     */
    Ok,

    /**
     * The command failed.
     *
     * @since 1.0.0
     */
    No,

    /**
     * The command was not understood.
     *
     * @since 1.0.0
     */
    Bad,

    /**
     * The server closes the connection.
     *
     * @since 1.0.0
     */
    Bye,

    /**
     * The connection is authenticated already.
     *
     * @since 1.0.0
     */
    PreAuth,
}
