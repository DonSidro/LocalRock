package com.kodraliu.localrock.shared.onboarding

import com.kodraliu.localrock.shared.http.ProdJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingAdminApiTest {

    @Test
    fun decodes_header_samples_and_defaults_missing_field_to_zero() {
        val v2 = ProdJson.decodeFromString<OnboardingSession>(
            """
            {
              "session_id": "sess-1",
              "query_samples": 0,
              "header_samples": 1,
              "has_public_key": false,
              "public_key_state": "collecting",
              "connected": false,
              "status": "in_progress"
            }
            """.trimIndent(),
        )
        assertEquals(0, v2.querySamples)
        assertEquals(1, v2.headerSamples)
        assertEquals(1, v2.totalSamples)

        val legacy = ProdJson.decodeFromString<OnboardingSession>(
            """{"session_id": "sess-0", "query_samples": 2, "has_public_key": true}""",
        )
        assertEquals(2, legacy.querySamples)
        assertEquals(0, legacy.headerSamples)
        assertEquals(2, legacy.totalSamples)

        val keyState = ProdJson.decodeFromString<KeyState>("""{"query_samples": 0, "header_samples": 2}""")
        assertEquals(0, keyState.querySamples)
        assertEquals(2, keyState.headerSamples)
    }

    @Test
    fun start_new_vacuum_session_posts_new_vacuum_flag_and_trimmed_name() = runTest {
        val requests = mutableListOf<Pair<String, String>>()
        val api = OnboardingAdminApi(
            HttpClient(
                MockEngine { request ->
                    assertEquals(HttpMethod.Post, request.method)
                    val bodyText = (request.body as TextContent).text
                    requests += request.url.encodedPath to bodyText
                    respond(
                        """{"session_id":"sess-new","status":"waiting"}""",
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                },
            ) {
                install(ContentNegotiation) { json(ProdJson) }
            },
        )

        api.startNewVacuumSession()
        api.startNewVacuumSession("   ")
        api.startNewVacuumSession("  Living Room  ")

        assertEquals(
            listOf(
                "/admin/api/onboarding/sessions" to """{"new_vacuum":true}""",
                "/admin/api/onboarding/sessions" to """{"new_vacuum":true}""",
                "/admin/api/onboarding/sessions" to """{"new_vacuum":true,"name":"Living Room"}""",
            ),
            requests,
        )
    }

    @Test
    fun status_line_shows_header_and_query_samples() {
        val headerOnly = OnboardingSession(
            querySamples = 0,
            headerSamples = 1,
            hasPublicKey = false,
            publicKeyState = "collecting",
            connected = false,
            status = "in_progress",
        )
        assertEquals(
            "samples=1 (header) • public key pending (collecting) • waiting • in_progress",
            formatOnboardingServerStatus(headerOnly),
        )

        val queryOnly = OnboardingSession(
            querySamples = 2,
            headerSamples = 0,
            hasPublicKey = true,
            publicKeyState = "ready",
            connected = false,
            status = "in_progress",
        )
        assertEquals(
            "samples=2 • public key recovered (ready) • waiting • in_progress",
            formatOnboardingServerStatus(queryOnly),
        )

        val mixed = OnboardingSession(querySamples = 1, headerSamples = 1, hasPublicKey = false)
        assertTrue(formatOnboardingServerStatus(mixed).startsWith("samples=2 (1 query, 1 header)"))
    }

    @Test
    fun timeout_guidance_recognizes_v2_header_sample_progress() {
        val withHeaderSample = OnboardingSession(querySamples = 0, headerSamples = 1, hasPublicKey = false)
        val message = onboardingTimedOutText(withHeaderSample.totalSamples, withHeaderSample.hasPublicKey, null)
        assertTrue("reached the server" in message)
        assertFalse("hasn't reported" in message)

        val noSamples = onboardingTimedOutText(0, hasPublicKey = false, guidance = "Check DNS.")
        assertTrue("hasn't reported" in noSamples)
        assertTrue(noSamples.endsWith(" Check DNS."))
    }
}
