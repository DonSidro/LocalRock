package com.kodraliu.localrock.shared.vacuum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RequestIdRangesTest {

    private val ranges = listOf(
        VacuumSession.PRIMARY_REQUEST_IDS,
        VacuumSession.MONITOR_REQUEST_IDS,
        VacuumSession.PROBE_REQUEST_IDS,
        VacuumSession.QUICK_ACTION_REQUEST_IDS,
    )

    @Test
    fun sessions_on_one_robot_never_share_a_request_id() {
        for ((i, a) in ranges.withIndex()) {
            for (b in ranges.drop(i + 1)) {
                assertTrue(a.last < b.first || b.last < a.first, "$a overlaps $b")
            }
        }
    }

    @Test
    fun the_ranges_tile_the_span_the_robot_accepts() {
        val sorted = ranges.sortedBy { it.first }
        assertEquals(10000, sorted.first().first)
        assertEquals(32767, sorted.last().last)
        sorted.zipWithNext { a, b -> assertEquals(a.last + 1, b.first, "gap between $a and $b") }
    }
}
