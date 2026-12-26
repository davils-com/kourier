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

package com.davils.kourier.imap

/**
 * The names of the metrics of the IMAP client.
 *
 * Every metric has the labels `client`, the name of the client, and `server`, its host and port; the metrics of
 * operations add `operation`, and counters by result add `outcome`.
 *
 * Clients that share a registry need a name each, since a series belongs to one `client` and `server`. The gauges of
 * the sessions and watches are written every five seconds and removed when the client closes or its scope is cancelled.
 *
 * @since 1.0.0
 */
public object ImapMetricNames {
    private const val PREFIX: String = "kourier.imap."

    /**
     * Whether the client is open, draining or closed.
     *
     * @since 1.0.0
     */
    public const val STATE: String = PREFIX + "state"

    /**
     * The operations the client ran, by `operation` and `outcome`: `succeeded`, `rejected`, `failed`, `refused` or
     * `closed`.
     *
     * @since 1.0.0
     */
    public const val OPERATIONS: String = PREFIX + "operations"

    /**
     * How long an operation took, retries included, by `operation`.
     *
     * @since 1.0.0
     */
    public const val OPERATION_DURATION: String = PREFIX + "operation.duration"

    /**
     * The sessions with the server, by `outcome`: `opened`, `failed` or `closed`.
     *
     * @since 1.0.0
     */
    public const val SESSIONS: String = PREFIX + "sessions"

    /**
     * The sessions that run an operation.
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
     * The mailboxes that are watched.
     *
     * @since 1.0.0
     */
    public const val WATCHES_ACTIVE: String = PREFIX + "watches.active"

    /**
     * The events the event bus did not take.
     *
     * @since 1.0.0
     */
    public const val EVENTS_REJECTED: String = PREFIX + "events.rejected"
}
