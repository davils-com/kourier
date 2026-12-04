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

import com.davils.kore.core.annotation.DavilsInternal

/**
 * The limits of the MIME parser.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @property maxParts the most parts a message may have.
 * @property maxDepth the deepest a multipart may nest.
 * @since 1.0.0
 */
@DavilsInternal
public class MimeLimits(public val maxParts: Int, public val maxDepth: Int)
