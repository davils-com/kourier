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

package com.davils.kourier.core.security

/**
 * Why a TLS handshake or a TLS connection failed.
 *
 * @property tag the stable, lower case name used in metrics, events and logs.
 * @since 1.0.0
 */
public enum class TlsFailure(public val tag: String) {
    /**
     * The certificate of the server chains to no trusted anchor or breaks a rule of the path validation.
     *
     * @since 1.0.0
     */
    Untrusted("untrusted"),

    /**
     * A certificate of the server is expired or not yet valid.
     *
     * @since 1.0.0
     */
    Expired("expired"),

    /**
     * A certificate of the server is revoked, or its revocation status is required and unknown.
     *
     * @since 1.0.0
     */
    Revoked("revoked"),

    /**
     * The certificate of the server does not name the host that was connected to.
     *
     * @since 1.0.0
     */
    HostnameMismatch("hostname_mismatch"),

    /**
     * The certificate of the server matches none of the configured pins.
     *
     * @since 1.0.0
     */
    PinMismatch("pin_mismatch"),

    /**
     * Client and server share no protocol version, cipher suite or group, or the server broke the protocol.
     *
     * @since 1.0.0
     */
    ProtocolMismatch("protocol_mismatch"),

    /**
     * The handshake failed for another reason.
     *
     * @since 1.0.0
     */
    Refused("refused"),

    /**
     * The server closed the TLS connection.
     *
     * @since 1.0.0
     */
    Closed("closed"),
}
