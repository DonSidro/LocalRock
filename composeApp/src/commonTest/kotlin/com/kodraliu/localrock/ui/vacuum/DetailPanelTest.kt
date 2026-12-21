package com.kodraliu.localrock.ui.vacuum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DetailPanelTest {

    @Test
    fun everyPanelHasANonBlankTitle() {
        DetailPanel.entries.forEach { panel ->
            assertTrue(panel.title().isNotBlank(), "empty title for $panel")
        }
    }

    @Test
    fun sidePaneShowsEveryPanelAndTheOverviewWithoutOne() {
        assertFalse(sidePaneShowsPanel(null))
        DetailPanel.entries.forEach { panel ->
            assertTrue(sidePaneShowsPanel(panel), "side pane should show $panel")
        }
    }

    @Test
    fun overviewChipFollowsTheRobotsMode() {
        val bal = com.kodraliu.localrock.shared.vacuum.VacuumFanPower.BALANCED
        val off = com.kodraliu.localrock.shared.vacuum.VacuumFanPower.OFF
        val low = com.kodraliu.localrock.shared.vacuum.WaterBoxMode.LOW
        val dry = com.kodraliu.localrock.shared.vacuum.WaterBoxMode.OFF
        assertEquals("VAC_MOP", selectedModeChipName(bal, low, null, 0))
        assertEquals("VACUUM", selectedModeChipName(bal, dry, null, 0))
        assertEquals("MOP", selectedModeChipName(off, low, null, 0))
        assertEquals("VAC_THEN_MOP", selectedModeChipName(bal, low, null, 1))
        assertEquals("SMART", selectedModeChipName(com.kodraliu.localrock.shared.vacuum.VacuumFanPower.SMART, com.kodraliu.localrock.shared.vacuum.WaterBoxMode.SMART, null, 0))
        assertNull(selectedModeChipName(com.kodraliu.localrock.shared.vacuum.VacuumFanPower.CUSTOM, low, null, 0))
    }
}
