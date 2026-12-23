package com.kodraliu.localrock.shared.notify

import com.kodraliu.localrock.shared.notify.WearPart.CLEANING_TRAY
import com.kodraliu.localrock.shared.notify.WearPart.FILTER
import com.kodraliu.localrock.shared.notify.WearPart.MAINTENANCE_BRUSH
import com.kodraliu.localrock.shared.notify.WearPart.MAIN_BRUSH
import com.kodraliu.localrock.shared.notify.WearPart.SENSORS
import com.kodraliu.localrock.shared.notify.WearPart.SIDE_BRUSH
import com.kodraliu.localrock.shared.vacuum.ConsumableStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class WornPartsTest {

    private val hour = 3600L

    @Test
    fun a_part_is_due_at_the_end_of_its_life_and_not_before() {
        val almost = ConsumableStatus(filterWorkTime = 150 * hour - 1)
        assertEquals(WornPartsNews(show = emptyList(), told = emptySet()), wornPartsNews(almost, told = emptySet()))
        val used = ConsumableStatus(filterWorkTime = 150 * hour)
        assertEquals(WornPartsNews(show = listOf(FILTER), told = setOf(FILTER)), wornPartsNews(used, told = emptySet()))
    }

    @Test
    fun each_part_has_its_own_counter_and_life() {
        val allUsed = ConsumableStatus(
            mainBrushWorkTime = 300 * hour,
            sideBrushWorkTime = 200 * hour,
            filterWorkTime = 150 * hour,
            sensorDirtyTime = 30 * hour,
            strainerWorkTime = 150, // The dock counts runs, not seconds.
            cleaningBrushWorkTime = 300,
        )
        fun due(status: ConsumableStatus) = wornPartsNews(status, told = emptySet()).show
        assertEquals(listOf(MAIN_BRUSH, SIDE_BRUSH, FILTER, SENSORS, CLEANING_TRAY, MAINTENANCE_BRUSH), due(allUsed))
        assertEquals(
            emptyList(),
            due(
                ConsumableStatus(
                    mainBrushWorkTime = 300 * hour - 1,
                    sideBrushWorkTime = 200 * hour - 1,
                    filterWorkTime = 150 * hour - 1,
                    sensorDirtyTime = 30 * hour - 1,
                    strainerWorkTime = 149,
                    cleaningBrushWorkTime = 299,
                ),
            ),
        )
    }

    @Test
    fun a_told_part_is_not_told_again() {
        val status = ConsumableStatus(filterWorkTime = 151 * hour)
        assertEquals(WornPartsNews(show = emptyList(), told = setOf(FILTER)), wornPartsNews(status, told = setOf(FILTER)))
    }

    @Test
    fun a_new_part_lists_everything_that_is_due() {
        val status = ConsumableStatus(filterWorkTime = 151 * hour, sensorDirtyTime = 31 * hour)
        assertEquals(
            WornPartsNews(show = listOf(FILTER, SENSORS), told = setOf(FILTER, SENSORS)),
            wornPartsNews(status, told = setOf(FILTER)),
        )
    }

    @Test
    fun a_reset_part_can_be_told_again() {
        val reset = ConsumableStatus(filterWorkTime = 0)
        assertEquals(WornPartsNews(show = emptyList(), told = emptySet()), wornPartsNews(reset, told = setOf(FILTER)))
    }

    @Test
    fun a_missing_counter_keeps_its_state() {
        assertEquals(
            WornPartsNews(show = emptyList(), told = setOf(FILTER)),
            wornPartsNews(ConsumableStatus(), told = setOf(FILTER)),
        )
    }
}
