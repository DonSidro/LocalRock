package com.kodraliu.localrock.shared.vacuum.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CarpetFlagsTest {

    @Test
    fun carpet_custom_flags_preserve_shape_and_id_and_allocate_custom_ids() {
        assertEquals("Global carpet settings", carpetSettingsSummary(INHERIT_GLOBAL_CARPET_FLAGS))
        assertFalse(decodeCarpetFlags(INHERIT_GLOBAL_CARPET_FLAGS).customEnabled)
        assertEquals(0, extractCarpetId(null))

        val custom = CarpetCustomSettings(
            customEnabled = true,
            cleanMode = CARPET_CLEAN_RISE,
            priorityClean = CARPET_PRIORITY_FIRST,
            addPressure = true,
            deepClean = true,
            longHaired = true,
            detectWire = true,
        )
        val encoded = encodeCarpetFlags(null, custom, existingCarpetIds = setOf(206, 207))
        val decoded = decodeCarpetFlags(encoded)
        assertTrue(decoded.customEnabled)
        assertEquals(208, decoded.carpetId)
        assertEquals(208, extractCarpetId(encoded))
        assertEquals(CARPET_CLEAN_RISE, decoded.cleanMode)
        assertEquals(CARPET_PRIORITY_FIRST, decoded.priorityClean)
        assertTrue(decoded.addPressure)
        assertTrue(decoded.deepClean)
        assertTrue(decoded.longHaired)
        assertTrue(decoded.detectWire)
        assertEquals(1, decoded.pileType)
        assertEquals("Custom · Vacuum only", carpetSettingsSummary(encoded))

        val firmwareReadback = encodeCarpetFlags(null, custom.copy(carpetId = 211))
        assertTrue(carpetUserFlagsMatch(encoded, firmwareReadback))

        val aiRoundBase = NEW_ROUND_CARPET_FLAGS or (88L shl 7)
        val roundAvoid = encodeCarpetFlags(
            aiRoundBase,
            CarpetCustomSettings(customEnabled = true, cleanMode = CARPET_CLEAN_AVOID),
        )
        val decodedRound = decodeCarpetFlags(roundAvoid)
        assertEquals(88, decodedRound.carpetId)
        assertEquals(1, decodedRound.shape)
        assertEquals("Custom · Avoid", carpetSettingsSummary(roundAvoid))

        val revertedRound = encodeCarpetFlags(roundAvoid, CarpetCustomSettings(customEnabled = false))
        val decodedReverted = decodeCarpetFlags(revertedRound)
        assertFalse(decodedReverted.customEnabled)
        assertEquals(88, decodedReverted.carpetId)
        assertEquals(1, decodedReverted.shape)

        val cross = encodeCarpetFlags(
            null,
            CarpetCustomSettings(customEnabled = true, priorityClean = CARPET_PRIORITY_CROSS),
        )
        assertEquals("Custom · Cross", carpetSettingsSummary(cross))
    }
}
