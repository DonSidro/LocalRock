package com.kodraliu.localrock.shared.http

import java.io.File
import java.net.Socket
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager

/**
 * TLS trust for the desktop app: the bundled JRE's CAs plus the operating system's.
 *
 * The bundled JRE trusts only its own `cacerts`, so a server behind a reverse proxy with a certificate
 * from the user's own CA (installed in Windows, the macOS keychain or the Linux CA bundle) failed for
 * both REST and MQTT. This is the desktop counterpart of Android's network security config, which
 * trusts system and user CAs. The JRE's list is kept rather than replaced: Windows fetches some public
 * roots only on first use, so its store alone can miss a CA that the JRE has.
 */
internal object DesktopTrust {
    val trustManager: X509ExtendedTrustManager by lazy {
        val jre = trustManagerFor(null)
        val os = osTrustStore()?.let { runCatching { trustManagerFor(it) }.getOrNull() }
        if (os == null) jre else EitherTrustManager(listOf(jre, os))
    }

    val sslContext: SSLContext by lazy {
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
    }

    /** Makes this the JVM default, which Paho (MQTT) uses. Call before any TLS connection. */
    fun install() {
        SSLContext.setDefault(sslContext)
    }

    private fun trustManagerFor(store: KeyStore?): X509ExtendedTrustManager =
        TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(store) }
            .trustManagers.filterIsInstance<X509ExtendedTrustManager>().first()

    /** The OS root store, or null when there is none to read (or it is empty). */
    private fun osTrustStore(): KeyStore? {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val store = when {
            // The current user's roots, which include the machine's and any the user imported.
            os.startsWith("windows") -> loadStore("Windows-ROOT")
            // KeychainStore-ROOT (JDK 23+) is the system roots plus admin-trusted CAs; older JDKs
            // only have KeychainStore, the user's login keychain, where a self-installed CA lands.
            os.startsWith("mac") -> loadStore("KeychainStore-ROOT") ?: loadStore("KeychainStore")
            else -> linuxBundle()
        }
        return store?.takeIf { it.size() > 0 }
    }

    private fun loadStore(type: String): KeyStore? =
        runCatching { KeyStore.getInstance(type).apply { load(null, null) } }.getOrNull()

    private fun linuxBundle(): KeyStore? {
        val bundle = LINUX_CA_BUNDLES.map(::File).firstOrNull { it.canRead() } ?: return null
        return runCatching {
            val certs = bundle.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificates(it) }
            KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                load(null, null)
                certs.forEachIndexed { i, cert -> setCertificateEntry("os-$i", cert) }
            }
        }.getOrNull()
    }

    private val LINUX_CA_BUNDLES = listOf(
        "/etc/ssl/certs/ca-certificates.crt", // Debian, Ubuntu, Arch
        "/etc/pki/tls/certs/ca-bundle.crt", // Fedora, RHEL
        "/etc/ssl/ca-bundle.pem", // openSUSE
    )
}

/**
 * Trusts a server or client chain when any of [delegates] does. Each delegate still runs its full
 * check (path validation, and endpoint identification where the connection asks for it).
 */
internal class EitherTrustManager(private val delegates: List<X509ExtendedTrustManager>) : X509ExtendedTrustManager() {
    init {
        require(delegates.isNotEmpty())
    }

    private inline fun firstTrusting(check: (X509ExtendedTrustManager) -> Unit) {
        var failure: CertificateException? = null
        for (d in delegates) {
            try {
                check(d)
                return
            } catch (e: CertificateException) {
                // The first error is reported: it is the JRE's, which names the missing anchor best.
                if (failure == null) failure = e else failure.addSuppressed(e)
            }
        }
        throw failure!!
    }

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) =
        firstTrusting { it.checkServerTrusted(chain, authType) }

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) =
        firstTrusting { it.checkServerTrusted(chain, authType, socket) }

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) =
        firstTrusting { it.checkServerTrusted(chain, authType, engine) }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
        firstTrusting { it.checkClientTrusted(chain, authType) }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket?) =
        firstTrusting { it.checkClientTrusted(chain, authType, socket) }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine?) =
        firstTrusting { it.checkClientTrusted(chain, authType, engine) }

    override fun getAcceptedIssuers(): Array<X509Certificate> =
        delegates.flatMap { it.acceptedIssuers.asList() }.distinctBy { it.subjectX500Principal to it.publicKey }.toTypedArray()
}
