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
import java.io.IOException

/**
 * Tells that a mail server broke its protocol, such as with a line that is too long or a reply that cannot be read.
 *
 * The message is constant text and never quotes what the server sent. Shared by the Kourier modules; consumers must
 * not use it.
 *
 * @param message what is wrong.
 * @since 1.0.0
 */
@DavilsInternal
public open class MailProtocolException(message: String) : IOException(message)
