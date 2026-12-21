package com.kodraliu.localrock.ui.vacuum

import com.kodraliu.localrock.shared.vacuum.map.ParsedMap
import com.kodraliu.localrock.shared.vacuum.map.ParsedMapPoint
import com.kodraliu.localrock.shared.vacuum.map.MapZone
import com.kodraliu.localrock.shared.vacuum.map.VirtualWall
import com.kodraliu.localrock.shared.vacuum.map.ZoneKind
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MapLayerKeysTest {
    private val map = ParsedMap(10, 10, ByteArray(100), emptyList(), 0.05f)

    @Test
    fun a_robot_that_moved_leaves_the_floor_and_zone_layers_as_they_were() {
        val moved = map.copy(robotMm = ParsedMapPoint(100, 200), pathMm = listOf(ParsedMapPoint(1, 2), ParsedMapPoint(3, 4)))
        assertEquals(map.floorKey(), moved.floorKey())
        assertEquals(map.restrictionsKey(), moved.restrictionsKey())
    }

    @Test
    fun a_changed_grid_or_carpet_redraws_the_floor() {
        assertNotEquals(map.floorKey(), map.copy(grid = ByteArray(100) { 128.toByte() }).floorKey())
        assertNotEquals(map.floorKey(), map.copy(carpetMask = ByteArray(100) { 1 }).floorKey())
    }

    @Test
    fun equal_bytes_reuse_the_floor_but_equal_hashes_alone_do_not() {
        val first = ByteArray(100).apply { this[1] = 31 }
        val second = ByteArray(100).apply { this[0] = 1 }
        assertEquals(first.contentHashCode(), second.contentHashCode())
        val key = map.copy(grid = first).floorKey()
        assertEquals(key, map.copy(grid = first.copyOf()).floorKey())
        assertNotEquals(key, map.copy(grid = second).floorKey())
    }

    @Test
    fun only_maps_with_visible_restrictions_need_an_overlay() {
        fun zone(kind: ZoneKind) = listOf(MapZone(0, 0, 100, 0, 100, 100, 0, 100, kind))
        assertNull(map.restrictionsKey())
        assertNotNull(map.copy(virtualWalls = listOf(VirtualWall(0, 0, 100, 100))).restrictionsKey())
        assertNotNull(map.copy(noGoZones = zone(ZoneKind.NO_GO)).restrictionsKey())
        assertNotNull(map.copy(noMopZones = zone(ZoneKind.NO_MOP)).restrictionsKey())
        assertNotNull(map.copy(carpetAreas = zone(ZoneKind.CARPET)).restrictionsKey())
        assertNotNull(map.copy(thresholds = zone(ZoneKind.THRESHOLD)).restrictionsKey())
    }
}
