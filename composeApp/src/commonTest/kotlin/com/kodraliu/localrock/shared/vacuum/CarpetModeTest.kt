package com.kodraliu.localrock.shared.vacuum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CarpetModeTest {
    @Test
    fun theLabelsFollowTheValuesTheRobotUses() {
        val options = carpetModeOptions(1)
        assertEquals("Avoid carpet", options[0])
        assertEquals("Rise (vacuum only)", options[1])
        assertEquals("Vacuum and mop (can wet carpet)", options[2])
    }

    @Test
    fun theOptionThatMopsTheCarpetSaysSo() {
        assertTrue("wet" in carpetModeOptions(1)[2])
        assertTrue("mop" in carpetModeOptions(1)[2])
    }

    @Test
    fun noBoostLabelRemains() {
        assertTrue(carpetModeOptions(1).none { it.contains("boost", ignoreCase = true) })
    }

    @Test
    fun dynamicLiftAppearsOnlyWhenTheRobotIsInIt() {
        assertEquals(3, carpetModeOptions(0).size)
        assertEquals(3, carpetModeOptions(2).size)
        assertEquals("Dynamic lift", carpetModeOptions(CARPET_MODE_DYNAMIC_LIFT)[3])
    }

    @Test
    fun dynamicLiftStaysAChoiceAfterTheRobotHasReportedIt() {
        // Saros 20 Neo (#35): it starts in Dynamic lift, and after a change to 2 it must still be listed.
        assertEquals("Dynamic lift", carpetModeOptions(2, dynamicLiftSeen = true)[3])
        val choices = carpetModeChoices(RobotSettings(carpetMode = 2, carpetDynamicLiftSeen = true))
        assertEquals(listOf(0, 1, 2, 3), choices.map { it.value })
    }

    @Test
    fun aModeTheRobotRefusedIsMarked() {
        val choices = carpetModeChoices(RobotSettings(carpetMode = 2, carpetModesRefused = setOf(1)))
        assertEquals("This robot doesn't accept this mode", choices[1].description)
        assertNull(choices[0].description)
        assertNull(choices[2].description)
    }
}
