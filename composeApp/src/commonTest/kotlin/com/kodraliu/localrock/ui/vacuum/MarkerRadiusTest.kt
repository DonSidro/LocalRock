package com.kodraliu.localrock.ui.vacuum

import kotlin.test.Test
import kotlin.test.assertEquals

class MarkerRadiusTest {
    @Test
    fun a_zoomed_in_small_map_caps_the_marker_on_screen() {
        // 20 px per cell would draw a 110 px radius at the nominal size
        assertEquals(15f, markerRadiusCells(20f, 9f, 15f) * 20f, 0.001f)
    }

    @Test
    fun a_zoomed_out_map_keeps_the_marker_readable() {
        assertEquals(9f, markerRadiusCells(0.5f, 9f, 15f) * 0.5f, 0.001f)
    }

    @Test
    fun a_mid_zoom_keeps_the_true_size_and_bad_input_falls_back() {
        assertEquals(MARKER_RADIUS_CELLS, markerRadiusCells(2f, 9f, 15f), 0.001f)
        assertEquals(MARKER_RADIUS_CELLS, markerRadiusCells(0f, 9f, 15f), 0.001f)
    }
}
