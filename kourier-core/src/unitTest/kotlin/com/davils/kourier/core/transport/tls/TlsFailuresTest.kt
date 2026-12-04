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

package com.davils.kourier.core.transport.tls

import com.davils.kourier.core.security.TlsFailure
import com.davils.krypt.tls.trust.TrustFailure
import com.davils.krypt.tls.trust.TrustRefusedException
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLProtocolException

private val expectedOfTrust: Map<TrustFailure, TlsFailure> = TrustFailure.entries.associateWith { failure ->
    when (failure) {
        TrustFailure.Expired -> TlsFailure.Expired

        TrustFailure.Revoked, TrustFailure.RevocationUnknown -> TlsFailure.Revoked

        TrustFailure.HostMismatch -> TlsFailure.HostnameMismatch

        TrustFailure.PinMismatch -> TlsFailure.PinMismatch

        TrustFailure.Malformed, TrustFailure.NoTrustedPath, TrustFailure.BadSignature,
        TrustFailure.AlgorithmNotPermitted, TrustFailure.NotAnAuthority, TrustFailure.KeyUsage,
        TrustFailure.Purpose, TrustFailure.PathTooLong, TrustFailure.NameConstraints, TrustFailure.Policy,
        TrustFailure.UnknownCriticalExtension, TrustFailure.MustStapleMissing,
        TrustFailure.TransparencyNotCompliant, TrustFailure.Unauthorized, TrustFailure.WrongSide,
        -> TlsFailure.Untrusted
    }
}

private fun handshakeCausedBy(cause: Throwable): SSLHandshakeException {
    val failure = SSLHandshakeException("handshake")
    failure.initCause(cause)
    return failure
}

class TlsFailuresTest : FunSpec({
    context("refusals of the trust of krypt") {
        test("map every trust failure") {
            expectedOfTrust.forEach { (trust, expected) -> TlsFailures.of(trust) shouldBe expected }
        }

        test("are found in the causes of a handshake failure") {
            val refused = TrustRefusedException(TrustFailure.PinMismatch)

            TlsFailures.of(handshakeCausedBy(refused)) shouldBe TlsFailure.PinMismatch
        }
    }

    context("failures of the JDK") {
        test("are classified by their type") {
            TlsFailures.of(handshakeCausedBy(CertificateExpiredException())) shouldBe TlsFailure.Expired
            TlsFailures.of(handshakeCausedBy(CertificateNotYetValidException())) shouldBe TlsFailure.Expired
            TlsFailures.of(SSLPeerUnverifiedException("peer")) shouldBe TlsFailure.HostnameMismatch
            TlsFailures.of(handshakeCausedBy(CertPathValidatorException())) shouldBe TlsFailure.Untrusted
            TlsFailures.of(SSLProtocolException("protocol")) shouldBe TlsFailure.ProtocolMismatch
            TlsFailures.of(SSLHandshakeException("handshake")) shouldBe TlsFailure.Untrusted
        }

        test("are refused when nothing names them") {
            TlsFailures.of(SSLException("other")) shouldBe TlsFailure.Refused
        }
    }
})
