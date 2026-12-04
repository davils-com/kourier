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

package com.davils.kourier.core.auth

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.krypt.core.SecretText

/**
 * Returns the secret as a string, for the encoding of an authentication exchange.
 *
 * The string cannot be wiped; it must only be used to build the bytes that are sent and never be kept. Shared by the
 * Kourier modules; consumers must not use it.
 *
 * @receiver the secret, which must not be destroyed.
 * @return the secret as text.
 * @throws IllegalStateException if the secret was destroyed.
 * @since 1.0.0
 */
@DavilsInternal
public fun SecretText.revealText(): String = reveal { characters -> String(characters) }
