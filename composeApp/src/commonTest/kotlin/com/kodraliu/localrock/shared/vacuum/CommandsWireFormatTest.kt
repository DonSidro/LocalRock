package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.schedule.nativeTimerState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CommandsWireFormatTest {

    @Test
    fun dnd_timer_uses_four_integer_array() {
        assertEquals(
            "[1,2,3,4]",
            JsonArray(dndTimerParams(1, 2, 3, 4)).toString(),
        )
    }

    @Test
    fun legacy_set_timer_and_upd_timer_match_robot_wire_format() {
        assertEquals(
            """[["1700000001",["0 0 * * *",["start_clean",{}]]]]""",
            JsonArray(legacySetTimerParams("1700000001", "0 0 * * *")).toString(),
        )
        assertEquals(
            """["1700000001","off"]""",
            JsonArray(legacyUpdTimerParams("1700000001", enabled = false)).toString(),
        )
        assertEquals(
            """["1700000001","on"]""",
            JsonArray(legacyUpdTimerParams("1700000001", enabled = true)).toString(),
        )
    }

    @Test
    fun native_timer_state_treats_post_fire_disable_as_off() {
        val raw = Json.parseToJsonElement("""[["t1","disable",["0 9 1 1 *",["start_clean",{}]]]]""")
        assertEquals("Off", nativeTimerState(raw, "t1"))
    }

    @Test
    fun set_homesec_password_includes_enable_old_and_new_fields() {
        assertEquals(
            """{"enable_password":1,"old_password":"","new_password":"abcd"}""",
            homesecPasswordParams("abcd").toString(),
        )
        assertEquals(
            """{"enable_password":1,"old_password":"oldhash","new_password":"newhash"}""",
            homesecPasswordParams("newhash", oldPasswordMd5Hex = "oldhash", enabled = true).toString(),
        )
        assertEquals(
            """{"enable_password":0,"old_password":"oldhash","new_password":""}""",
            homesecPasswordParams("", oldPasswordMd5Hex = "oldhash", enabled = false).toString(),
        )
    }

    @Test
    fun segment_clean_omits_or_includes_clean_order_mode_and_map_status_bit7_clears_loaded_flag() {
        assertEquals(
            """[{"segments":[16,18],"repeat":1}]""",
            JsonArray(segmentCleanParams(listOf(16, 18), repeat = 1)).toString(),
        )
        assertEquals(
            """[{"segments":[16,18],"repeat":2,"clean_order_mode":1}]""",
            JsonArray(segmentCleanParams(listOf(16, 18), repeat = 2, cleanOrderMode = 1)).toString(),
        )
        assertEquals(1, VacuumStatus(mapStatus = 7).loadedMapFlag)
        assertEquals(UNSAVED_MAP_FLAG, VacuumStatus(mapStatus = 253).loadedMapFlag)
        assertNull(VacuumStatus(mapStatus = 128).loadedMapFlag)
        assertNull(VacuumStatus(mapStatus = 131).loadedMapFlag)
        assertEquals("Roborock Robotic Vacuum Cleaner", ProductCatalog.displayName("roborock.vacuum.a389"))
    }
}
