package com.kodraliu.localrock.ui.vacuum

import com.kodraliu.localrock.shared.vacuum.MopRoute
import com.kodraliu.localrock.shared.vacuum.RoomCleanMode
import com.kodraliu.localrock.shared.vacuum.VacuumFanPower
import com.kodraliu.localrock.shared.vacuum.WaterBoxMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CleaningModeOptionsTest {

    @Test
    fun max_plus_code_is_108() {
        assertEquals(108, VacuumFanPower.MAX_PLUS)
    }

    @Test
    fun max_plus_is_only_offered_in_vacuum_only_manual_tab() {
        assertTrue((VacuumFanPower.MAX_PLUS to "MAX+") in fanOptionsForTab(2, supportsMaxPlus = true))
        assertFalse(fanOptionsForTab(2, supportsMaxPlus = false).any { it.first == VacuumFanPower.MAX_PLUS })
        assertFalse(fanOptionsForTab(0, supportsMaxPlus = true).any { it.first == VacuumFanPower.MAX_PLUS })
        assertFalse(fanOptionsForTab(3, supportsMaxPlus = true).any { it.first == VacuumFanPower.MAX_PLUS })
    }

    @Test
    fun leaving_vacuum_only_tab_steps_max_plus_down_to_max() {
        assertEquals(VacuumFanPower.MAX, fanPowerForManualMode(0, VacuumFanPower.MAX_PLUS))
        assertEquals(VacuumFanPower.MAX, fanPowerForManualMode(3, VacuumFanPower.MAX_PLUS))
        assertEquals(VacuumFanPower.OFF, fanPowerForManualMode(1, VacuumFanPower.MAX_PLUS))
        assertEquals(VacuumFanPower.MAX_PLUS, fanPowerForManualMode(2, VacuumFanPower.MAX_PLUS))

        assertEquals(VacuumFanPower.TURBO, fanPowerForManualMode(0, VacuumFanPower.TURBO))
        assertEquals(VacuumFanPower.MAX, fanPowerForManualMode(3, VacuumFanPower.MAX))
        assertEquals(VacuumFanPower.BALANCED, fanPowerForManualMode(2, VacuumFanPower.OFF))
        assertEquals(VacuumFanPower.BALANCED, fanPowerForManualMode(0, null))
    }

    @Test
    fun per_room_offers_max_plus_only_when_water_is_off() {
        assertTrue((VacuumFanPower.MAX_PLUS to "MAX+") in roomFanOptionsForWater(WaterBoxMode.OFF, supportsMaxPlus = true))
        assertFalse(roomFanOptionsForWater(WaterBoxMode.OFF, supportsMaxPlus = false).any { it.first == VacuumFanPower.MAX_PLUS })
        assertFalse(roomFanOptionsForWater(WaterBoxMode.LOW, supportsMaxPlus = true).any { it.first == VacuumFanPower.MAX_PLUS })
        assertFalse(roomFanOptionsForWater(WaterBoxMode.MEDIUM, supportsMaxPlus = true).any { it.first == VacuumFanPower.MAX_PLUS })
        assertFalse(roomFanOptionsForWater(WaterBoxMode.HIGH, supportsMaxPlus = true).any { it.first == VacuumFanPower.MAX_PLUS })
    }

    @Test
    fun per_room_fan_power_adjusts_when_water_changes() {
        assertEquals(VacuumFanPower.MAX, roomFanPowerForWater(VacuumFanPower.MAX_PLUS, WaterBoxMode.LOW))
        assertEquals(VacuumFanPower.MAX_PLUS, roomFanPowerForWater(VacuumFanPower.MAX_PLUS, WaterBoxMode.OFF))
        assertEquals(VacuumFanPower.BALANCED, roomFanPowerForWater(VacuumFanPower.OFF, WaterBoxMode.OFF))
        assertEquals(VacuumFanPower.TURBO, roomFanPowerForWater(VacuumFanPower.TURBO, WaterBoxMode.MEDIUM))
    }

    @Test
    fun room_mode_summary_formats_max_plus_and_other_modes() {
        assertEquals(
            "Vacuum MAX+",
            roomModeSummary(RoomCleanMode(16, VacuumFanPower.MAX_PLUS, WaterBoxMode.OFF, MopRoute.STANDARD)),
        )
        assertEquals(
            "Vacuum Standard, mop Low",
            roomModeSummary(RoomCleanMode(16, VacuumFanPower.BALANCED, WaterBoxMode.LOW, MopRoute.STANDARD)),
        )
        assertEquals(
            "Mop High",
            roomModeSummary(RoomCleanMode(16, VacuumFanPower.OFF, WaterBoxMode.HIGH, MopRoute.STANDARD)),
        )
    }
}
