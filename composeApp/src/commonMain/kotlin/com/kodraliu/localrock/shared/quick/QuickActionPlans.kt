package com.kodraliu.localrock.shared.quick

import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.notify.CLEANING_STATES
import com.kodraliu.localrock.shared.vacuum.UNSAVED_MAP_FLAG
import com.kodraliu.localrock.shared.vacuum.VacuumStateCodes
import com.kodraliu.localrock.shared.vacuum.VacuumStatus
import com.kodraliu.localrock.shared.vacuum.isDockedAndIdle

/**
 * What Start does for a robot in [status], the same choice the main button on the robot's screen
 * makes: Pause while cleaning (here: nothing to do), Resume while paused, a full clean otherwise.
 */
internal sealed interface StartPlan {
    data object AlreadyCleaning : StartPlan

    /** [inCleaning] is the paused job's kind: 1 a full clean, 2 zones, 3 rooms. */
    data class Resume(val inCleaning: Int?) : StartPlan

    /** [mapFlag] picks the saved room order of the loaded map; null when the robot's state is unknown. */
    data class FullClean(val mapFlag: Int?) : StartPlan
}

internal fun startPlan(status: VacuumStatus?): StartPlan = when {
    status == null -> StartPlan.FullClean(null)
    status.state in CLEANING_STATES -> StartPlan.AlreadyCleaning
    status.state == VacuumStateCodes.PAUSED -> StartPlan.Resume(status.inCleaning)
    // VacuumRepository.currentFloorFlag: the loaded map, or map 0 while none is reported.
    else -> StartPlan.FullClean(status.loadedMapFlag?.takeIf { it != UNSAVED_MAP_FLAG } ?: 0)
}

/** States in which the robot is out on a job, so Pause has something to stop. */
internal val PAUSABLE_STATES: Set<Int> = CLEANING_STATES + setOf(
    VacuumStateCodes.STARTING,
    VacuumStateCodes.RETURNING_HOME,
    VacuumStateCodes.GOING_TO_TARGET,
)

/** An unknown state is paused anyway: a pause the robot did not need does no harm. */
internal fun shouldPause(status: VacuumStatus?): Boolean = status?.state == null || status.state in PAUSABLE_STATES

internal enum class DockPlan { SEND, ALREADY_DOCKED, ALREADY_GOING }

internal fun dockPlan(status: VacuumStatus?): DockPlan = when {
    status == null -> DockPlan.SEND
    status.isDockedAndIdle() -> DockPlan.ALREADY_DOCKED
    status.state == VacuumStateCodes.RETURNING_HOME || status.state == VacuumStateCodes.DOCKING -> DockPlan.ALREADY_GOING
    else -> DockPlan.SEND
}

/** Rooms are only cleaned from a robot that is not already out on a job. */
internal fun busyForRooms(status: VacuumStatus?): Boolean = status?.state in PAUSABLE_STATES

/**
 * The saved full-clean order to apply, as [com.kodraliu.localrock.shared.vacuum.VacuumRepository.clean]
 * applies it: rooms no longer on the map are left out, and with no map to check against the order
 * is used as saved.
 */
internal fun fullCleanOrder(saved: List<Int>, segmentsOnMap: Set<Int>?): List<Int> =
    if (segmentsOnMap.isNullOrEmpty()) saved else saved.filter { it in segmentsOnMap }

/** The requested segments the robot's map does not have; empty when the map could not be read. */
internal fun unknownSegments(requested: List<Int>, segmentsOnMap: Set<Int>?): List<Int> =
    if (segmentsOnMap == null) emptyList() else requested.filter { it !in segmentsOnMap }

internal sealed interface RobotPick {
    data class Found(val device: Device) : RobotPick
    data object NoRobots : RobotPick
    data object NotFound : RobotPick
    data class Ambiguous(val names: List<String>) : RobotPick
}

/**
 * The robot a request is for: the one it names, else the one the app last opened, else the only
 * one. Only robots the app can talk to (with a local key) count.
 */
internal fun pickRobot(devices: List<Device>, wanted: String?, lastOpened: String?): RobotPick {
    val robots = devices.filter { it.localKey != null }
    if (wanted != null) return robots.find { it.duid == wanted }?.let { RobotPick.Found(it) } ?: RobotPick.NotFound
    if (robots.isEmpty()) return RobotPick.NoRobots
    robots.find { it.duid == lastOpened }?.let { return RobotPick.Found(it) }
    return robots.singleOrNull()?.let { RobotPick.Found(it) } ?: RobotPick.Ambiguous(robots.map { it.name })
}
