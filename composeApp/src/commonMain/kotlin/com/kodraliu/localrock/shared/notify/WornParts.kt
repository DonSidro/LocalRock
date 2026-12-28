package com.kodraliu.localrock.shared.notify

import com.kodraliu.localrock.shared.vacuum.ConsumableStatus

/** A part whose wear the robot counts. AppSettings stores the names, so renaming one repeats its alert. */
enum class WearPart(val label: String, private val life: Long, private val used: (ConsumableStatus) -> Long?) {
    MAIN_BRUSH("main brush", ConsumableStatus.MAIN_BRUSH_LIFETIME_S, { it.mainBrushWorkTime }),
    SIDE_BRUSH("side brush", ConsumableStatus.SIDE_BRUSH_LIFETIME_S, { it.sideBrushWorkTime }),
    FILTER("filter", ConsumableStatus.FILTER_LIFETIME_S, { it.filterWorkTime }),
    SENSORS("sensors", ConsumableStatus.SENSOR_LIFETIME_S, { it.sensorDirtyTime }),
    CLEANING_TRAY("cleaning tray", ConsumableStatus.STRAINER_LIFETIME_RUNS, { it.strainerWorkTime }),
    MAINTENANCE_BRUSH("maintenance brush", ConsumableStatus.CLEANING_BRUSH_LIFETIME_RUNS, { it.cleaningBrushWorkTime });

    /** Whether its counted life is over; null when the robot did not report the counter. */
    fun isDue(status: ConsumableStatus): Boolean? = used(status)?.let { it >= life }
}

/** [show] is every part that is due when at least one of them is news, and empty otherwise. */
data class WornPartsNews(val show: List<WearPart>, val told: Set<WearPart>)

/** What to announce, given the parts already [told]. A part whose counter was reset can be announced again. */
fun wornPartsNews(status: ConsumableStatus, told: Set<WearPart>): WornPartsNews {
    val due = WearPart.entries.filter { it.isDue(status) ?: (it in told) }
    return WornPartsNews(show = if (told.containsAll(due)) emptyList() else due, told = due.toSet())
}
