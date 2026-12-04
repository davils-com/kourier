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

package com.davils.kourier.core.transport.tls.fixture

import java.security.Principal
import java.security.cert.Certificate
import javax.net.ssl.SSLSession
import javax.net.ssl.SSLSessionContext

internal class StubSession(var packetSize: Int, private val applicationSize: Int) : SSLSession {
    override fun getId(): ByteArray = ByteArray(0)

    override fun getSessionContext(): SSLSessionContext? = null

    override fun getCreationTime(): Long = 0L

    override fun getLastAccessedTime(): Long = 0L

    override fun invalidate() = Unit

    override fun isValid(): Boolean = true

    override fun putValue(name: String, value: Any) = Unit

    override fun getValue(name: String): Any? = null

    override fun removeValue(name: String) = Unit

    override fun getValueNames(): Array<String> = emptyArray()

    override fun getPeerCertificates(): Array<Certificate> = emptyArray()

    override fun getLocalCertificates(): Array<Certificate> = emptyArray()

    override fun getPeerPrincipal(): Principal? = null

    override fun getLocalPrincipal(): Principal? = null

    override fun getCipherSuite(): String = ""

    override fun getProtocol(): String = ""

    override fun getPeerHost(): String? = null

    override fun getPeerPort(): Int = -1

    override fun getPacketBufferSize(): Int = packetSize

    override fun getApplicationBufferSize(): Int = applicationSize
}
