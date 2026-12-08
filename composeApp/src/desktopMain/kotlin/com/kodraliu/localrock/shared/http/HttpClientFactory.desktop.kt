package com.kodraliu.localrock.shared.http

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.logging.Logger

actual fun newPlatformHttpClient(
    block: HttpClientConfig<*>.() -> Unit
): HttpClient = HttpClient(OkHttp) {
    // OkHttp builds its own trust manager from the JRE's CAs; use the one that also trusts the OS store.
    engine {
        config { sslSocketFactory(DesktopTrust.sslContext.socketFactory, DesktopTrust.trustManager) }
    }
    block()
}

actual fun platformHttpLogger(): Logger = object : Logger {
    override fun log(message: String) {
        println("[VacLocalHttp] $message")
    }
}
