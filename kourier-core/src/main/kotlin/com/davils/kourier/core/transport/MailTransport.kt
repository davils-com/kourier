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

package com.davils.kourier.core.transport

import com.davils.kore.core.annotation.DavilsInternal

/**
 * Opens connections to one mail server.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @since 1.0.0
 */
@DavilsInternal
public fun interface MailTransport {
    /**
     * Opens a new connection; a connection with implicit TLS is returned after its handshake.
     *
     * @return the connection.
     * @throws java.io.IOException if the server cannot be reached or the handshake fails.
     * @since 1.0.0
     */
    public suspend fun connect(): MailConnection
}
