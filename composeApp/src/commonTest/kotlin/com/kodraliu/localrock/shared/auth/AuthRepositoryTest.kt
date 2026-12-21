package com.kodraliu.localrock.shared.auth

import com.kodraliu.localrock.shared.http.ProdJson
import com.kodraliu.localrock.shared.settings.AppSettings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import com.kodraliu.localrock.shared.demo.DemoData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which failed re-logins may forget the stored email/code. Bodies mirror local_roborock_server's error payloads. */
class AuthRepositoryTest {

    private val settings = AppSettings(MapSettings()).also { it.writeLoginCredentials("a@b.c", "123456") }

    @Test
    fun server_switch_requires_logout() = runTest {
        settings.setServerBaseUrl("https://home")
        val auth = repo("", HttpStatusCode.OK)
        auth.enterDemo()
        auth.changeServer("https://other")
        assertEquals("https://home", settings.serverBaseUrl.value)
        auth.logout()
        auth.changeServer("https://other")
        assertEquals("https://other", settings.serverBaseUrl.value)
    }

    private fun repo(
        body: String,
        status: HttpStatusCode,
        contentType: String = "application/json",
    ) = AuthRepository(
        settings,
        LoginApi(HttpClient(MockEngine {
            respond(body, status, headersOf(HttpHeaders.ContentType, contentType))
        }) {
            install(ContentNegotiation) { json(ProdJson) }
        }),
    )

    private suspend fun assertCredentialsKept(body: String, status: HttpStatusCode, contentType: String = "application/json") {
        assertNull(repo(body, status, contentType).reLogin())
        assertEquals("a@b.c" to "123456", settings.readLoginCredentials())
    }

    @Test
    fun rejected_credentials_are_forgotten() = runTest {
        val repo = repo(
            """{"code":2010,"msg":"invalid_credentials","data":{"reason":"invalid_login_pin","auth":"code"}}""",
            HttpStatusCode.Unauthorized,
        )

        assertNull(repo.reLogin())
        assertNull(settings.readLoginCredentials())
    }

    @Test
    fun disabled_new_connections_keep_the_credentials() = runTest {
        assertCredentialsKept(
            """{"code":40301,"msg":"new_connections_disabled","data":{"reason":"new_connections_disabled","flow":"login"}}""",
            HttpStatusCode.Forbidden,
        )
    }

    /** Built in https://github.com/Python-roborock/local_roborock_server/blob/206d560f622836fc0a58f221e042858c475564cc/src/roborock_local_server/bundled_backend/https_server/routes/auth/service.py#L107-L120 */
    @Test
    fun server_not_ready_keeps_the_credentials() = runTest {
        assertCredentialsKept(
            """{"code":41201,"msg":"cloud_user_data_required",
               "data":{"reason":"cloud_snapshot_missing","hint":"Fetch cloud data once ...",
                 "required_snapshot":"/data/cloud.json","missing_fields":["rriot"]}}""",
            HttpStatusCode.PreconditionFailed,
        )
    }

    @Test
    fun server_errors_with_an_envelope_keep_the_credentials() = runTest {
        assertCredentialsKept("""{"code":500,"msg":"internal_error"}""", HttpStatusCode.InternalServerError)
    }

    @Test
    fun non_json_errors_keep_the_credentials() = runTest {
        assertCredentialsKept("Bad Gateway", HttpStatusCode.BadGateway, "text/plain")
    }

    @Test
    fun a_delayed_relogin_cannot_restore_a_signed_out_session() = runTest {
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val client = HttpClient(MockEngine {
            started.complete(Unit)
            resume.await()
            respond("""{"code":200,"data":${ProdJson.encodeToString(DemoData.userData)}}""")
        }) { install(ContentNegotiation) { json(ProdJson) } }
        try {
            val auth = AuthRepository(settings, LoginApi(client))
            val pending = async { auth.reLogin() }
            started.await()
            auth.logout()
            resume.complete(Unit)
            assertNull(pending.await())
            assertNull(auth.userData.value)
            assertNull(settings.readUserDataJson())
            assertNull(settings.readLoginCredentials())
        } finally {
            client.close()
        }
    }

    @Test
    fun logout_clears_household_data_and_keeps_the_server_address() = runTest {
        settings.setServerBaseUrl("https://example.test")
        settings.setCameraPin("one", "1234")
        settings.setWifiCredentials("home", "secret")
        settings.setAdminPassword("admin")
        settings.setLastOpenedDuid("one")
        val auth = repo("", HttpStatusCode.OK)
        auth.logout()
        assertNull(settings.wifiPassword.value)
        assertNull(settings.wifiSsid.value)
        assertNull(settings.adminPassword.value)
        assertNull(settings.cameraPin("one"))
        assertNull(settings.lastOpenedDuid.value)
        assertEquals("https://example.test", settings.serverBaseUrl.value)
    }
}
