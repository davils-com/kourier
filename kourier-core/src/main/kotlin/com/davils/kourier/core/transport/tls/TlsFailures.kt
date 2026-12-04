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
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLProtocolException
import kotlin.reflect.KClass

internal object TlsFailures {
    private const val DEPTH: Int = 16

    private val classes: List<Pair<KClass<out Throwable>, TlsFailure>> = listOf(
        CertificateExpiredException::class to TlsFailure.Expired,
        CertificateNotYetValidException::class to TlsFailure.Expired,
        SSLPeerUnverifiedException::class to TlsFailure.HostnameMismatch,
        CertPathValidatorException::class to TlsFailure.Untrusted,
        SSLProtocolException::class to TlsFailure.ProtocolMismatch,
    )

    fun of(cause: Throwable): TlsFailure {
        val trusted = TrustFailure.of(cause)
        if (trusted != null) return of(trusted)
        val causes = generateSequence(cause) { failure -> failure.cause }
        val chain = causes.take(DEPTH).toList()
        val specific = chain.firstNotNullOfOrNull(::classified)
        val isHandshake = chain.any { failure -> failure is SSLHandshakeException }
        return specific ?: TlsFailure.Untrusted.takeIf { isHandshake } ?: TlsFailure.Refused
    }

    fun of(failure: TrustFailure): TlsFailure = when (failure) {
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

    private fun classified(failure: Throwable): TlsFailure? =
        classes.firstOrNull { (type, _) -> type.isInstance(failure) }?.second
}
