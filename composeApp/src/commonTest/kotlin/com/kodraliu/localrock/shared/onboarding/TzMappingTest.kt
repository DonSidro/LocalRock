package com.kodraliu.localrock.shared.onboarding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TzMappingTest {

    @Test
    fun posix_and_country_from_known_tz() {
        assertEquals("PST8PDT,M3.2.0,M11.1.0", posixTzFromIana("America/Los_Angeles"))
        assertEquals("us", countryDomainFromIana("America/Los_Angeles"))
        assertEquals("CET-1CEST,M3.5.0,M10.5.0/3", posixTzFromIana("Europe/Berlin"))
        assertEquals("de", countryDomainFromIana("Europe/Berlin"))
    }

    @Test
    fun puerto_rico_uses_ast_without_dst() {
        // Puerto Rico is UTC-4 year-round and never observes DST, so the POSIX string must
        // not carry US DST rules. Reusing EST5EDT would put the robot's clock and schedules
        // an hour off for the whole US winter.
        assertEquals("AST4", posixTzFromIana("America/Puerto_Rico"))
        assertEquals("us", countryDomainFromIana("America/Puerto_Rico"))
        assertTrue("America/Puerto_Rico" in supportedIanaTimezones())
    }

    @Test
    fun unknown_falls_back_to_default() {
        assertEquals(DEFAULT_POSIX_TZ, posixTzFromIana("Mars/Phobos"))
        assertEquals(DEFAULT_COUNTRY_DOMAIN, countryDomainFromIana("Mars/Phobos"))
    }

    @Test
    fun central_europe_zones_map_to_cet() {
        // These zones were missing before, so European users fell back to the US default and
        // their robot ran schedules six hours late (#178).
        val cet = "CET-1CEST,M3.5.0,M10.5.0/3"
        for (zone in listOf(
            "Europe/Warsaw", "Europe/Vienna", "Europe/Zurich", "Europe/Madrid", "Europe/Rome",
            "Europe/Prague", "Europe/Brussels", "Europe/Stockholm", "Europe/Dublin", "Europe/Lisbon",
        )) {
            assertTrue(zone in supportedIanaTimezones(), "$zone should be supported")
            val posix = posixTzFromIana(zone)
            assertTrue(
                posix == cet || posix.startsWith("GMT0") || posix.startsWith("WET0"),
                "$zone should map to a European POSIX string, got $posix",
            )
            assertNotEquals(DEFAULT_COUNTRY_DOMAIN, countryDomainFromIana(zone))
        }
    }

    @Test
    fun device_timezone_is_always_usable() {
        // Whatever the host reports, onboarding must receive an IANA-shaped id or the default.
        val zone = deviceIanaTimezone()
        assertTrue(zone.isNotBlank())
        assertTrue(zone == DEFAULT_IANA_TZ || "/" in zone, "deviceIanaTimezone returned unusable id: $zone")
    }

    @Test
    fun sanitizeStackServer_stripsApiPrefix() {
        // Roborock firmware always concatenates "api-" + token.r, so the canonical input
        // is "api-<host>" and the function strips that prefix. Inputs without "api-" are
        // passed through host-only with a trailing slash.
        assertEquals("foo.example.com/", sanitizeStackServer("api-foo.example.com"))
        assertEquals("foo.example.com/", sanitizeStackServer("https://api-foo.example.com/some/path"))
        assertEquals("api.roborock.kodraliu.com/", sanitizeStackServer("https://api.roborock.kodraliu.com"))
        assertEquals("plain.example.com/", sanitizeStackServer("plain.example.com"))
    }

    @Test
    fun sanitizeStackServer_rejectsEmpty() {
        assertFailsWith<IllegalArgumentException> { sanitizeStackServer("") }
        assertFailsWith<IllegalArgumentException> { sanitizeStackServer("https://") }
    }
}
