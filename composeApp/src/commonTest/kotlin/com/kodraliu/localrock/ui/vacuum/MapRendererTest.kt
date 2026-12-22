package com.kodraliu.localrock.ui.vacuum

import androidx.compose.ui.graphics.Color
import com.kodraliu.localrock.shared.vacuum.map.ParsedMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class MapRendererTest {

    private fun mapOf(width: Int, height: Int) =
        ParsedMap(width = width, height = height, grid = ByteArray(width * height), rooms = emptyList(), resolution = 0.05f)

    @Test
    fun a_selected_room_keeps_its_hue_but_comes_up_bright() {
        // The dark theme's blue-ish room tint: blue is its strongest channel, and stays so when picked.
        val muted = Color(0xFF1F3140)
        val vivid = vividOf(muted)

        assertTrue(vivid.blue > vivid.green && vivid.green > vivid.red, "hue should stay blue")
        assertTrue(maxOf(vivid.red, vivid.green, vivid.blue) > 0.9f, "should be bright")
        assertTrue(vivid.blue > muted.blue + 0.4f, "should be far brighter than the muted tint")
    }

    @Test
    fun different_room_tints_stay_different_colours_when_picked() {
        val tints = listOf(0xFF1E3A38, 0xFF1F3140, 0xFF24382A, 0xFF3A3328, 0xFF2E2A3B, 0xFF38292A)
            .map { vividOf(Color(it)) }

        // A warm tint must not come out the same as a cool one, or every pick would look alike.
        assertEquals(tints.size, tints.toSet().size)
        assertTrue(tints[3].red > tints[3].blue, "the brown-orange tint should stay warm")
        assertTrue(tints[1].blue > tints[1].red, "the blue tint should stay cool")
    }

    @Test
    fun a_grey_tint_has_no_hue_to_keep_so_it_just_comes_up_lighter() {
        val vivid = vividOf(Color(0xFF444444))

        assertEquals(vivid.red, vivid.green)
        assertEquals(vivid.green, vivid.blue)
        assertTrue(vivid.red > 0.5f)
    }

    @Test
    fun a_typical_map_is_drawn_at_three_times_the_grid() {
        assertEquals(3, supersampleFor(mapOf(300, 400)))
        assertEquals(3, supersampleFor(mapOf(800, 800)))
    }

    @Test
    fun a_large_map_is_drawn_smaller_so_it_cannot_run_the_device_out_of_memory() {
        // 2400 / 1000 = 2, and anything past 2400 cells a side is drawn at the grid's own size.
        assertEquals(2, supersampleFor(mapOf(1000, 10)))
        assertEquals(1, supersampleFor(mapOf(2400, 4)))
        assertEquals(1, supersampleFor(mapOf(5000, 2)))
    }

    @Test
    fun interior_walls_separate_scanned_floor_even_with_the_same_room_id() {
        val floor = 128.toByte()
        val map = mapOf(6, 1).copy(grid = byteArrayOf(127, floor, 127, 127, floor, 127))
        assertFalse(map.isInteriorWall(0, 0))
        assertTrue(map.isInteriorWall(2, 0))
        assertTrue(map.isInteriorWall(3, 0))
        assertFalse(map.isInteriorWall(5, 0))
        val vertical = map.copy(width = 1, height = 6)
        assertTrue(vertical.isInteriorWall(0, 2))
        assertFalse(map.copy(grid = byteArrayOf(0, floor, 127, 0, floor, 0)).isInteriorWall(2, 0))
    }

    @Test
    fun only_wall_pieces_of_40_cm_or_more_are_drawn() {
        fun wallRow(cells: Int) = mapOf(cells + 2, 3).let { map ->
            val grid = ByteArray(map.grid.size) { 128.toByte() }
            for (x in 1..cells) grid[map.width + x] = 127
            map.copy(grid = grid)
        }
        assertEquals(0, wallRow(7).wallLines().count { it })
        assertEquals(8, wallRow(8).wallLines().count { it })
        // The legacy grid leaves walls at the edge of the map to the outline.
        val edge = wallRow(8).copy(height = 2, grid = wallRow(8).grid.copyOfRange(0, 20), originalGrid = ByteArray(20))
        assertEquals(0, edge.wallLines().count { it })
    }

    @Test
    fun b01_room_cells_participate_in_framing_and_outlines() {
        val map = mapOf(5, 1).copy(grid = byteArrayOf(0, 2, 2, 2, 0))
        assertEquals(3, map.floorCells)
        val bounds = map.contentBoundsNorm()
        assertEquals(0.2f, bounds.left)
        assertEquals(0.8f, bounds.right)
        assertTrue(mapOutlineLoops(map).isNotEmpty())
    }
}
