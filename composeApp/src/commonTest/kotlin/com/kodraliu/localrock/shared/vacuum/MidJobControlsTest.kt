package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.vacuum.map.parseLegacyMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MidJobControlsTest {

    private fun hexForBits(vararg bits: Int): String {
        val maxBit = bits.maxOrNull() ?: return "0"
        val nibbles = IntArray((maxBit / 4) + 1)
        for (bit in bits) {
            nibbles[bit / 4] = nibbles[bit / 4] or (1 shl (bit % 4))
        }
        return nibbles.reversed().joinToString("") { it.toString(16) }
    }

    @Test
    fun skip_support_matches_bits_25_and_161() {
        assertTrue(isSkipCleanAreaSupported(hexForBits(25)))
        assertTrue(isSkipCleanAreaSupported(hexForBits(161)))
        assertTrue(isSkipCleanAreaSupported("508A977F7EFEFFFF"))
        assertFalse(isSkipCleanAreaSupported("0000000000002000"))
        assertFalse(isSkipCleanAreaSupported(null))
        assertFalse(isSkipCleanAreaSupported(""))
    }

    @Test
    fun add_zones_support_matches_bit_26() {
        assertTrue(isAddCleanZonesSupported(hexForBits(26)))
        assertTrue(isAddCleanZonesSupported("508A977F7EFEFFFF"))
        assertFalse(isAddCleanZonesSupported("0000000000002000"))
        assertFalse(isAddCleanZonesSupported(null))
        assertFalse(isAddCleanZonesSupported(""))
    }

    @Test
    fun skip_command_and_params_match_official_app_capture() {
        assertEquals("app_skip_current_cleaning_area", APP_SKIP_CURRENT_CLEANING_AREA)
        assertEquals("""{"source":2}""", SKIP_CURRENT_CLEANING_AREA_PARAMS.toString())
    }

    @Test
    fun in_cleaning_resume_commands_include_combined_segment_and_zone_jobs() {
        assertEquals(listOf("app_start"), inCleaningResumeCommands(1))
        assertEquals(listOf("resume_zoned_clean"), inCleaningResumeCommands(2))
        assertEquals(listOf("resume_segment_clean"), inCleaningResumeCommands(3))
        assertEquals(listOf("resume_segment_clean", "resume_zoned_clean"), inCleaningResumeCommands(IN_CLEANING_SEGMENT_ZONE))
        assertEquals(emptyList(), inCleaningResumeCommands(0))
        assertEquals(emptyList(), inCleaningResumeCommands(null))
    }

    @Test
    fun mid_job_skip_and_add_zone_availability_follow_state_and_support() {
        val activeClean = VacuumStatus(state = VacuumStateCodes.CLEANING, inCleaning = 1)
        val activeSegment = VacuumStatus(state = VacuumStateCodes.SEGMENT_CLEANING, inCleaning = 3)
        val activeZoned = VacuumStatus(state = VacuumStateCodes.ZONED_CLEANING, inCleaning = 2)
        val pausedCombined = VacuumStatus(state = VacuumStateCodes.PAUSED, inCleaning = IN_CLEANING_SEGMENT_ZONE)
        val washingBreak = VacuumStatus(state = VacuumStateCodes.WASHING_MOP, inCleaning = 3)
        val spotClean = VacuumStatus(state = VacuumStateCodes.SPOT_CLEANING, inCleaning = 1)
        val dockedIdle = VacuumStatus(state = VacuumStateCodes.CHARGING, inCleaning = 0)

        assertTrue(activeClean.canSkipCurrentArea(supported = true))
        assertTrue(activeSegment.canSkipCurrentArea(supported = true))
        assertTrue(activeZoned.canSkipCurrentArea(supported = true))
        assertTrue(pausedCombined.canSkipCurrentArea(supported = true))
        assertFalse(washingBreak.canSkipCurrentArea(supported = true))
        assertFalse(spotClean.canSkipCurrentArea(supported = true))
        assertFalse(dockedIdle.canSkipCurrentArea(supported = true))
        assertFalse(activeSegment.canSkipCurrentArea(supported = false))

        assertTrue(activeClean.canAddExtraZones(supported = true))
        assertTrue(activeSegment.canAddExtraZones(supported = true))
        assertTrue(activeZoned.canAddExtraZones(supported = true))
        assertTrue(pausedCombined.canAddExtraZones(supported = true))
        assertTrue(washingBreak.canAddExtraZones(supported = true))
        assertFalse(spotClean.canAddExtraZones(supported = true))
        assertFalse(dockedIdle.canAddExtraZones(supported = true))
        assertFalse(activeSegment.canAddExtraZones(supported = false))
    }

    @Test
    fun legacy_map_decodes_active_zones_block_6_and_active_rooms_block_11() {
        val header = ByteArray(20).also { b -> b[0] = 0x72; b[1] = 0x72; putU16(b, 2, 20) }
        val image = ByteArray(28 + 4).also { b ->
            putU16(b, 0, 2); putU16(b, 2, 28); putU32(b, 4, 4)
            putU32(b, 12, 0); putU32(b, 16, 0); putU32(b, 20, 2); putU32(b, 24, 2)
        }
        // Block 6: 2 rectangles (8 bytes each: u16 x1, y1, x2, y2) with unordered corners on the second entry
        val block6 = ByteArray(12 + 16).also { b ->
            putU16(b, 0, 6); putU16(b, 2, 12); putU32(b, 4, 16); putU16(b, 8, 2)
            putU16(b, 12, 24000); putU16(b, 14, 25000); putU16(b, 16, 26000); putU16(b, 18, 27000)
            putU16(b, 20, 29000); putU16(b, 22, 31000); putU16(b, 24, 28000); putU16(b, 26, 30000)
        }
        // Block 11: 3 segment IDs (u8 each)
        val block11 = ByteArray(12 + 3).also { b ->
            putU16(b, 0, 11); putU16(b, 2, 12); putU32(b, 4, 3); putU16(b, 8, 3)
            b[12] = 16; b[13] = 18; b[14] = 21
        }

        val parsed = parseLegacyMap(header + image + block6 + block11)
        assertEquals(
            listOf(
                ZoneRect(24000, 25000, 26000, 27000),
                ZoneRect(28000, 30000, 29000, 31000),
            ),
            parsed.activeZones,
        )
        assertEquals(listOf(16, 18, 21), parsed.activeRoomIds)
    }

    private fun putU16(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xff).toByte()
        b[off + 1] = ((v ushr 8) and 0xff).toByte()
    }

    private fun putU32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xff).toByte()
        b[off + 1] = ((v ushr 8) and 0xff).toByte()
        b[off + 2] = ((v ushr 16) and 0xff).toByte()
        b[off + 3] = ((v ushr 24) and 0xff).toByte()
    }
}
