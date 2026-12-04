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
import com.davils.kourier.core.security.TlsFailure
import java.io.IOException

/**
 * Tells that a TLS handshake or a TLS connection failed, and why.
 *
 * Shared by the Kourier modules; consumers must not use it.
 *
 * @property failure why the TLS failed.
 * @param cause the failure of the TLS engine, or null.
 * @since 1.0.0
 */
@DavilsInternal
public class TlsException(public val failure: TlsFailure, cause: Throwable? = null) :
    IOException("TLS failed: ${failure.tag}", cause) {
    /**
     * Finds the TLS failure in a chain of causes.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val DEPTH: Int = 16

        /**
         * Returns the first [TlsException] in the causes of [failure], [failure] itself included.
         *
         * @param failure the failure to search; at most 16 causes deep.
         * @return the TLS failure, or null if there is none.
         * @since 1.0.0
         */
        public fun findOrNull(failure: Throwable): TlsException? {
            val causes = generateSequence(failure) { cause -> cause.cause }
            return causes.take(DEPTH).firstNotNullOfOrNull { cause -> cause as? TlsException }
        }
    }
}
