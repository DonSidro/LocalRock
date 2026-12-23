package com.kodraliu.localrock.shared.device

import com.kodraliu.localrock.shared.auth.AuthRepository
import com.kodraliu.localrock.shared.auth.HawkCreds
import com.kodraliu.localrock.shared.auth.LoginApi
import com.kodraliu.localrock.shared.http.HawkAuth
import com.kodraliu.localrock.shared.http.ProdJson
import com.kodraliu.localrock.shared.settings.AppSettings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeviceDeleteTest {

    private fun jsonClient(handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData) =
        HttpClient(MockEngine { request -> handler(request) }) {
            install(ContentNegotiation) { json(ProdJson) }
        }

    @Test
    fun deleteDevice_sends_delete_and_succeeds_when_deleted_true() = runTest {
        var method: HttpMethod? = null
        var encodedPath: String? = null
        val api = DeviceApi(jsonClient { req ->
            method = req.method
            encodedPath = req.url.encodedPath
            respond(
                """{"success":true,"code":200,"msg":"success","data":{"deleted":true,"duid":"abc 123"}}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        })

        api.deleteDevice("abc 123")

        assertEquals(HttpMethod.Delete, method)
        assertEquals("/user/devices/abc%20123", encodedPath)
    }

    @Test
    fun deleteDevice_rejects_legacy_server_that_falls_through_to_get_device() = runTest {
        val api = DeviceApi(jsonClient {
            respond(
                """{"success":true,"code":200,"msg":"success","data":{"duid":"duid-1","name":"Vacuum"}}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        })

        val ex = assertFailsWith<DeviceApiException> {
            api.deleteDevice("duid-1")
        }

        assertEquals(501, ex.responseCode)
        assertTrue(ex.message!!.contains("does not support removing robots", ignoreCase = true))
    }

    @Test
    fun deleteDevice_surfaces_404_and_401_errors() = runTest {
        val notFoundApi = DeviceApi(jsonClient {
            respond(
                """{"success":false,"code":404,"msg":"device_not_found","data":{"deleted":false,"duid":"missing"}}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        })
        val e404 = assertFailsWith<DeviceApiException> { notFoundApi.deleteDevice("missing") }
        assertEquals(404, e404.responseCode)

        val unauthApi = DeviceApi(jsonClient {
            respond(
                """{"code":40101,"msg":"authentication_required","data":{"reason":"invalid_hawk"}}""",
                HttpStatusCode.Unauthorized,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        })
        val e401 = assertFailsWith<DeviceApiException> { unauthApi.deleteDevice("duid-1") }
        assertEquals(40101, e401.responseCode)
    }

    @Test
    fun repository_removeDevice_prunes_state_on_success_and_preserves_on_failure() = runTest {
        var allowDelete = false
        val client = jsonClient { req ->
            val path = req.url.encodedPath
            val payload = when {
                path == "/api/v1/getHomeDetail" ->
                    """{"success":true,"code":200,"msg":"success","data":{"rrHomeId":42}}"""
                path == "/v3/user/homes/42" ->
                    """{"success":true,"code":200,"msg":"success","data":{"id":42,"name":"Home","devices":[
                        {"duid":"d1","name":"Bot 1","localKey":"k1","productId":"p1","online":true},
                        {"duid":"d2","name":"Bot 2","localKey":"k2","productId":"p1","online":false}
                    ],"products":[{"id":"p1","name":"Qrevo","model":"roborock.vacuum.a87"}]}}"""
                path == "/user/devices/d1" && req.method == HttpMethod.Delete && allowDelete ->
                    """{"success":true,"code":200,"msg":"success","data":{"deleted":true,"duid":"d1"}}"""
                path == "/user/devices/d1" && req.method == HttpMethod.Delete ->
                    """{"success":false,"code":404,"msg":"device_not_found","data":{"deleted":false,"duid":"d1"}}"""
                path.endsWith("/last_known") ->
                    """{"success":true,"code":200,"msg":"success","data":{"known":true}}"""
                else -> error("Unexpected request ${req.method} $path")
            }
            respond(payload, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }

        val settings = AppSettings(MapSettings())
        val auth = AuthRepository(settings, LoginApi(client)).apply { enterDemo() }
        val repo = DeviceRepository(
            deviceApi = DeviceApi(client),
            authRepository = auth,
            isDemo = { false },
            probe = { it.online },
        )

        repo.refresh()
        assertEquals(listOf("d1", "d2"), repo.devices.value.map { it.duid })

        // Server rejects delete -> robot stays in repository
        assertFailsWith<DeviceApiException> { repo.removeDevice("d1") }
        assertEquals(listOf("d1", "d2"), repo.devices.value.map { it.duid })

        // Server accepts delete -> robot pruned from devices, products, and home
        allowDelete = true
        repo.removeDevice("d1")
        assertEquals(listOf("d2"), repo.devices.value.map { it.duid })
        assertFalse("d1" in repo.productsByDuid.value)
        assertEquals(listOf("d2"), repo.home.value?.devices?.map { it.duid })
    }

    @Test
    fun appSettings_clearDeviceData_removes_only_target_robot_keys() {
        val settings = AppSettings(MapSettings())
        settings.setLastOpenedDuid("d1")
        settings.setCameraPin("d1", "1234")
        settings.setMapRotation("d1", 90)
        settings.setMap3D("d1", true)
        settings.setMap3DYaw("d1", 12f)
        settings.setMap3DTilt("d1", 40f)
        settings.setCleanOrder("d1", 0, listOf(16, 17))
        settings.setCleanOrder("d1", 1, listOf(18))

        settings.setCameraPin("d2", "9999")
        settings.setMapRotation("d2", 180)
        settings.setCleanOrder("d2", 0, listOf(21, 22))

        settings.clearDeviceData("d1")

        assertNull(settings.lastOpenedDuid.value)
        assertNull(settings.cameraPin("d1"))
        assertEquals(0, settings.mapRotation("d1"))
        assertFalse(settings.map3D("d1"))
        assertEquals(emptyList(), settings.cleanOrder("d1", 0))
        assertEquals(emptyList(), settings.cleanOrder("d1", 1))

        assertEquals("9999", settings.cameraPin("d2"))
        assertEquals(180, settings.mapRotation("d2"))
        assertEquals(listOf(21, 22), settings.cleanOrder("d2", 0))
    }

    @Test
    fun deleteDevice_works_with_HawkAuth_installed() = runTest {
        var authHeader: String? = null
        val client = HttpClient(MockEngine { req ->
            authHeader = req.headers[HttpHeaders.Authorization]
            respond(
                """{"success":true,"code":200,"msg":"success","data":{"deleted":true,"duid":"6anJBEbb02A2xKm7QMIGSw"}}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }) {
            install(ContentNegotiation) { json(ProdJson) }
            install(HawkAuth) {
                credsProvider = { HawkCreds(id = "rrid", session = "sess", key = "secret") }
                nowSeconds = { 1_700_000_000L }
                nonceProvider = { "nonce123" }
            }
        }

        DeviceApi(client).deleteDevice("6anJBEbb02A2xKm7QMIGSw")

        assertTrue(authHeader?.startsWith("Hawk ") == true)
    }
}
