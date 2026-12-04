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

package com.davils.kourier.testing.tls

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import javax.net.ssl.SSLEngineResult.HandshakeStatus

class TestTlsTest : FunSpec({
    context("a test pki") {
        test("hands out pem for a server in a container") {
            val pki = TestTls.create()

            pki.certificatePem shouldStartWith BEGIN
            pki.certificatePem.split(BEGIN).size shouldBe CHAIN_PARTS
            pki.privateKeyPem shouldContain "PRIVATE KEY"
            pki.pins.pins
                .isEmpty()
                .shouldBeFalse()
        }

        test("hands out client and server contexts that can start a handshake") {
            val pki = TestTls.create(hosts = listOf(HOST), addresses = listOf("::1"))
            val client = pki.client.createEngine(HOST, PORT)
            val pinned = pki.client { pins = pki.pins }.createEngine(HOST, PORT)
            val server = pki.server.createEngine()

            client.useClientMode shouldBe true
            pinned.useClientMode shouldBe true
            server.useClientMode shouldBe false
            client.beginHandshake()
            client.handshakeStatus shouldBe HandshakeStatus.NEED_WRAP
        }
    }
})

private const val PORT: Int = 993
private const val HOST: String = "mail.test"
private const val BEGIN: String = "-----BEGIN CERTIFICATE-----"
private const val CHAIN_PARTS: Int = 3
