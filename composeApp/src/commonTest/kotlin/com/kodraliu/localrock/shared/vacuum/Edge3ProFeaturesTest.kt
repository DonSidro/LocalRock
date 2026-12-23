package com.kodraliu.localrock.shared.vacuum

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Edge3ProFeaturesTest {

    private fun hexForBits(vararg bits: Int): String {
        var mask = 0.toString()
        val maxBit = bits.maxOrNull() ?: return "0"
        val nibbles = IntArray((maxBit / 4) + 1)
        for (bit in bits) {
            nibbles[bit / 4] = nibbles[bit / 4] or (1 shl (bit % 4))
        }
        return nibbles.reversed().joinToString("") { it.toString(16) }
    }

    @Test
    fun lds_lifting_is_shown_only_when_bit_79_is_set_and_bit_116_is_absent() {
        val bit79Only = supportedBetaFeatures(hexForBits(79)).map { it.id }
        assertTrue("lds_lifting" in bit79Only)
        assertFalse("low_area_access" in bit79Only)

        val both79And116 = supportedBetaFeatures(hexForBits(79, 116)).map { it.id }
        assertFalse("lds_lifting" in both79And116)
        assertTrue("low_area_access" in both79And116)
    }

    @Test
    fun carpet_side_brush_lift_is_excluded_when_bit_119_is_set() {
        assertTrue("carpet_side_brush_lift" in supportedBetaFeatures(hexForBits(104)).map { it.id })
        assertFalse("carpet_side_brush_lift" in supportedBetaFeatures(hexForBits(104, 119)).map { it.id })
    }

    @Test
    fun alternative_feature_bits_enable_adaptilift_battery_and_duplex() {
        for (bit in listOf(75, 113)) {
            assertTrue("adaptilift_long_carpet" in supportedBetaFeatures(hexForBits(bit)).map { it.id })
        }
        for (bit in listOf(72, 74)) {
            assertTrue("optimize_battery" in supportedBetaFeatures(hexForBits(bit)).map { it.id })
        }
        for (bit in listOf(115, 146)) {
            assertTrue("full_duplex" in supportedBetaFeatures(hexForBits(bit)).map { it.id })
        }
    }

    @Test
    fun switch_status_masks_decode_offline_carpet_first_replenish_and_cross_carpet() {
        val statusJson = Json.parseToJsonElement("""[{"switch_status":57}]""") // 1 | 8 | 16 | 32 = 57
        fun readMask(id: String): BetaFeatureState {
            val def = BetaFeatureDefs.first { it.id == id }
            val parsed = parseFeatureReply(def, statusJson)
            return BetaFeatureState(def, value = parsed?.value, key = parsed?.key, reply = parsed?.reply)
        }
        for (id in listOf("offline_map", "carpet_first", "dirty_replenish_clean", "cross_carpet")) {
            val state = readMask(id)
            assertTrue(state.toggleable, id)
            assertTrue(state.enabled, id)
        }
    }

    @Test
    fun dynamic_lift_appears_when_supported_even_before_seen() {
        val options = carpetModeOptions(0, dynamicLiftSeen = false, supportsDynamicLift = true)
        assertEquals(listOf("Avoid carpet", "Rise (vacuum only)", "Vacuum and mop (can wet carpet)", "Dynamic lift"), options)
        assertEquals(4, carpetModeChoices(RobotSettings(carpetMode = 0), supportsDynamicLift = true).size)
    }

    @Test
    fun water_slide_maps_30_levels_and_tier_labels() {
        assertEquals(221, WaterBoxMode.fromSlideLevel(1))
        assertEquals(235, WaterBoxMode.fromSlideLevel(15))
        assertEquals(250, WaterBoxMode.fromSlideLevel(30))

        assertEquals(1, WaterBoxMode.toSlideLevel(221))
        assertEquals(5, WaterBoxMode.toSlideLevel(WaterBoxMode.LOW))
        assertEquals(15, WaterBoxMode.toSlideLevel(WaterBoxMode.MEDIUM))
        assertEquals(25, WaterBoxMode.toSlideLevel(WaterBoxMode.HIGH))
        assertEquals(30, WaterBoxMode.toSlideLevel(250))

        assertTrue(WaterBoxMode.isSlideLevel(221))
        assertTrue(WaterBoxMode.isSlideLevel(250))
        assertFalse(WaterBoxMode.isSlideLevel(200))

        assertEquals("Very Light", WaterBoxMode.slideTierLabel(1))
        assertEquals("Medium", WaterBoxMode.slideTierLabel(15))
        assertEquals("Extreme", WaterBoxMode.slideTierLabel(30))
    }

    @Test
    fun room_clean_mode_extended_repeat_and_sequence_round_trip() {
        val extended = listOf(
            RoomCleanMode(segment = 1, fanPower = 103, waterBoxMode = 235, mopMode = 300, repeat = 2, seqType = 1),
        )
        val encoded = customizeCleanModeData(extended)
        assertEquals(
            """[{"fan_power":103,"mop_mode":300,"segment":1,"water_box_mode":235,"repeat":2,"seq_type":1}]""",
            encoded.toString(),
        )
        val parsed = parseCustomizeCleanMode(encoded)
        assertEquals(1, parsed.size)
        assertEquals(2, parsed[0].repeat)
        assertEquals(1, parsed[0].seqType)
        assertTrue(parsed[0].hasExtendedFields)
        assertTrue(roomCleanModesStored(extended, parsed))
    }
}
