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

package com.davils.kourier.smtp

/**
 * The names of the metrics of the SMTP client.
 *
 * Every metric has the labels `client`, the name of the client, and `server`, its host and port; counters by result
 * add `outcome`.
 *
 * Clients that share a registry need a name each, since a series belongs to one `client` and `server`. The gauges of
 * the sessions are written every five seconds and removed when the client closes or its scope is cancelled.
 *
 * @since 1.0.0
 */
public object SmtpMetricNames {
    private const val PREFIX: String = "kourier.smtp."

    /**
     * Whether the client is open, draining or closed.
     *
     * @since 1.0.0
     */
    public const val STATE: String = PREFIX + "state"

    /**
     * The mails the client sent, by `outcome`: `delivered`, `rejected`, `failed`, `refused` or `closed`.
     *
     * @since 1.0.0
     */
    public const val MESSAGES: String = PREFIX + "messages"

    /**
     * The recipients of delivered mails, by `outcome`: `accepted` or `rejected`.
     *
     * @since 1.0.0
     */
    public const val RECIPIENTS: String = PREFIX + "recipients"

    /**
     * The sessions with the server, by `outcome`: `opened`, `failed` or `closed`.
     *
     * @since 1.0.0
     */
    public const val SESSIONS: String = PREFIX + "sessions"

    /**
     * The sessions that are delivering a mail.
     *
     * @since 1.0.0
     */
    public const val SESSIONS_ACTIVE: String = PREFIX + "sessions.active"

    /**
     * The sessions that wait in the pool.
     *
     * @since 1.0.0
     */
    public const val SESSIONS_IDLE: String = PREFIX + "sessions.idle"

    /**
     * How long sending a mail took, retries included.
     *
     * @since 1.0.0
     */
    public const val SEND_DURATION: String = PREFIX + "send.duration"

    /**
     * The size of the mails the client sent, in bytes.
     *
     * @since 1.0.0
     */
    public const val MESSAGE_SIZE: String = PREFIX + "message.size"

    /**
     * The events the event bus did not take.
     *
     * @since 1.0.0
     */
    public const val EVENTS_REJECTED: String = PREFIX + "events.rejected"
}
