package com.kodraliu.localrock.shared.quick

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class QuickActionLinkTest {

    private fun roundTrip(request: QuickActionRequest) =
        assertEquals(request, QuickActionLink.parse(QuickActionLink.build(request)))

    @Test
    fun every_action_survives_a_round_trip() {
        roundTrip(QuickActionRequest(QuickAction.Start))
        roundTrip(QuickActionRequest(QuickAction.Pause, duid = "abc123"))
        roundTrip(QuickActionRequest(QuickAction.Dock, duid = "abc123"))
        roundTrip(QuickActionRequest(QuickAction.CleanRooms(listOf(16, 17, 3)), duid = "abc123"))
        roundTrip(QuickActionRequest(QuickAction.RunRoutine(1795102086673L)))
    }

    @Test
    fun links_have_a_stable_readable_form() {
        assertEquals("localrock://quick?do=start", QuickActionLink.build(QuickActionRequest(QuickAction.Start)))
        assertEquals(
            "localrock://quick?do=clean_rooms&rooms=16%2C17&duid=d1",
            QuickActionLink.build(QuickActionRequest(QuickAction.CleanRooms(listOf(16, 17)), duid = "d1")),
        )
        assertEquals(
            "localrock://quick?do=routine&routine=42",
            QuickActionLink.build(QuickActionRequest(QuickAction.RunRoutine(42))),
        )
    }

    @Test
    fun a_duid_with_reserved_characters_is_encoded_and_decoded() {
        val odd = "a b&c=d/e?f"
        val link = QuickActionLink.build(QuickActionRequest(QuickAction.Dock, duid = odd))
        assertEquals(odd, QuickActionLink.parse(link)?.duid)
    }

    @Test
    fun the_static_shortcut_links_parse() {
        // The Android shortcuts.xml entries use these exact strings.
        assertEquals(QuickActionRequest(QuickAction.Start), QuickActionLink.parse("localrock://quick?do=start"))
        assertEquals(QuickActionRequest(QuickAction.Pause), QuickActionLink.parse("localrock://quick?do=pause"))
        assertEquals(QuickActionRequest(QuickAction.Dock), QuickActionLink.parse("localrock://quick?do=dock"))
    }

    @Test
    fun other_schemes_and_hosts_are_refused() {
        assertNull(QuickActionLink.parse("https://quick?do=start"))
        assertNull(QuickActionLink.parse("localrock://other?do=start"))
        assertNull(QuickActionLink.parse("localrock://quickly?do=start"))
        assertNull(QuickActionLink.parse("localrock://quick"))
        assertNull(QuickActionLink.parse("localrock://quick?"))
        assertNull(QuickActionLink.parse(""))
    }

    @Test
    fun unknown_or_missing_actions_are_refused() {
        assertNull(QuickActionLink.parse("localrock://quick?do=explode"))
        assertNull(QuickActionLink.parse("localrock://quick?duid=d1"))
        assertNull(QuickActionLink.parse("localrock://quick?do="))
    }

    @Test
    fun malformed_queries_are_refused() {
        assertNull(QuickActionLink.parse("localrock://quick?do=start&do=dock"))
        assertNull(QuickActionLink.parse("localrock://quick?do=start&duid"))
        assertNull(QuickActionLink.parse("localrock://quick?=start"))
        assertNull(QuickActionLink.parse("localrock://quick?do=start&duid="))
        assertNull(QuickActionLink.parse("localrock://quick?do=start&duid=%20"))
    }

    @Test
    fun parameters_that_do_not_belong_to_the_action_are_refused() {
        assertNull(QuickActionLink.parse("localrock://quick?do=start&rooms=1"))
        assertNull(QuickActionLink.parse("localrock://quick?do=dock&routine=5"))
        assertNull(QuickActionLink.parse("localrock://quick?do=routine&routine=5&rooms=1"))
        assertNull(QuickActionLink.parse("localrock://quick?do=pause&extra=1"))
    }

    @Test
    fun room_lists_must_be_positive_distinct_and_bounded() {
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms"))
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms="))
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms=1,,2"))
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms=1,x"))
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms=0"))
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms=-3"))
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms=4,4"))
        val tooMany = (1..QuickActionLink.MAX_ROOMS + 1).joinToString(",")
        assertNull(QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms=$tooMany"))
        val most = (1..QuickActionLink.MAX_ROOMS).joinToString(",")
        assertEquals(
            QuickAction.CleanRooms((1..QuickActionLink.MAX_ROOMS).toList()),
            QuickActionLink.parse("localrock://quick?do=clean_rooms&rooms=$most")?.action,
        )
    }

    @Test
    fun routine_ids_must_be_positive_numbers() {
        assertNull(QuickActionLink.parse("localrock://quick?do=routine"))
        assertNull(QuickActionLink.parse("localrock://quick?do=routine&routine=abc"))
        assertNull(QuickActionLink.parse("localrock://quick?do=routine&routine=0"))
        assertNull(QuickActionLink.parse("localrock://quick?do=routine&routine=-1"))
        assertNull(QuickActionLink.parse("localrock://quick?do=routine&routine=99999999999999999999"))
    }

    @Test
    fun a_room_clean_needs_at_least_one_room() {
        assertFailsWith<IllegalArgumentException> { QuickAction.CleanRooms(emptyList()) }
    }
}
