package com.kodraliu.localrock.shared.http

import java.net.Socket
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DesktopTrustTest {
    /** Trusts everything, or nothing with [message]; counts the server checks it was asked for. */
    private class FakeTrust(private val message: String? = null) : X509ExtendedTrustManager() {
        var serverChecks = 0
        private fun check() {
            serverChecks++
            if (message != null) throw CertificateException(message)
        }
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = check()
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) = check()
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) = check()
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = check()
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) = check()
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) = check()
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    @Test fun aChainOnlyTheOsTrustsIsAccepted() {
        val jre = FakeTrust("no trust anchor in cacerts")
        val os = FakeTrust()
        EitherTrustManager(listOf(jre, os)).checkServerTrusted(emptyArray(), "RSA", null as SSLEngine?)
        assertEquals(1, jre.serverChecks)
        assertEquals(1, os.serverChecks)
    }

    @Test fun theJreIsAskedFirstAndTheOsOnlyWhenItRefuses() {
        val jre = FakeTrust()
        val os = FakeTrust()
        EitherTrustManager(listOf(jre, os)).checkServerTrusted(emptyArray(), "RSA", null as Socket?)
        assertEquals(1, jre.serverChecks)
        assertEquals(0, os.serverChecks)
    }

    @Test fun aChainNeitherTrustsFailsWithTheJreReason() {
        val e = assertFailsWith<CertificateException> {
            EitherTrustManager(listOf(FakeTrust("jre says no"), FakeTrust("os says no")))
                .checkServerTrusted(emptyArray(), "RSA")
        }
        assertEquals("jre says no", e.message)
        assertEquals("os says no", e.suppressed.single().message)
    }

    @Test fun onWindowsTheUsersRootStoreIsTrustedAlongsideTheJre() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val jreIssuers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(null as KeyStore?) }
            .trustManagers.filterIsInstance<X509ExtendedTrustManager>().first()
            .acceptedIssuers.map { it.subjectX500Principal }.toSet()
        val windows = KeyStore.getInstance("Windows-ROOT").apply { load(null, null) }
        val windowsOnly = windows.aliases().toList()
            .mapNotNull { windows.getCertificate(it) as? X509Certificate }
            .filter { it.subjectX500Principal !in jreIssuers }
        val trusted = DesktopTrust.trustManager.acceptedIssuers.map { it.subjectX500Principal }.toSet()
        assertTrue(trusted.containsAll(jreIssuers), "every CA the JRE trusts is still trusted")
        assertTrue(windowsOnly.all { it.subjectX500Principal in trusted }, "roots only Windows has are trusted too")
    }
}
