package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.notify.CLEANING_STATES

/**
 * How far through its current clean job a robot is, derived from [VacuumStatus].
 *
 * [percent] is [VacuumStatus.cleanPercent] clamped to 0..100, and null while no job is running
 * (in_cleaning 0) or on a robot that never reports the field. Monotonicity within one run is the
 * caller's concern: the robot can answer a poll with a lower figure than the last one, and a bar
 * that moves backwards reads as a bug, so a consuming flow should keep the max until the job
 * ends.
 */
data class CleanProgress(
    /** 0..100, or null when the job is over or the robot does not report it. */
    val percent: Int?,
    /** True from the first cleaning state until the job is over, through mid-job breaks. */
    val jobActive: Boolean,
    /** What the robot is doing right now; a break freezes [percent] but changes the phase. */
    val phase: Phase,
) {
    enum class Phase {
        /** Actively cleaning: vacuuming, mopping, spot, zone, segment. */
        Cleaning,

        /** Paused by the user mid-job. */
        Paused,

        /**
         * Mid-job break: returning to the dock to recharge, washing or drying the mop, attaching
         * or detaching the mop. The robot is not cleaning and the percentage is frozen, but the
         * job is not over.
         */
        Break,

        /** The job has finished, been stopped, the robot is reporting an error, or it docked. */
        Over,
    }
}

/**
 * Mid-job states the robot passes through *inside* one clean job: heading back to the dock to
 * recharge, washing or drying the mop, emptying the bin, and attaching or detaching the mop.
 * They are not the end, so a progress display must stay up through them with its percent frozen;
 * the end is in_cleaning clearing once the job is over.
 *
 * [SETUP_MOP] and [TEARDOWN_MOP] are confirmed on a real clean-then-mop run (QX Revo Ultra 2):
 * the robot detaches the mop at the start of the job (charging → 34 → cleaning) and attaches it
 * in the middle, between emptying the bin and the mop pass (22 → 33 → 25 → cleaning). Both are
 * passive robot reports; no app command triggers either.
 */
internal val MID_JOB_STATES = setOf(
    VacuumStateCodes.RETURNING_HOME,
    VacuumStateCodes.CHARGING,
    VacuumStateCodes.CHARGING_COMPLETE,
    VacuumStateCodes.WASHING_MOP,
    VacuumStateCodes.GOING_TO_WASH_MOP,
    VacuumStateCodes.DRYING_MOP,
    VacuumStateCodes.EMPTYING_BIN,
    VacuumStateCodes.SETUP_MOP,
    VacuumStateCodes.TEARDOWN_MOP,
)

/**
 * True while a clean job is running: the robot is cleaning, paused, or on a mid-job break, and
 * [VacuumStatus.inCleaning] is non-zero. in_cleaning stays set through the breaks inside one job
 * (recharging, washing the mop) and goes to 0 only when the job is over — the same boundary the
 * notifications use. A robot that does not report the field at all is taken at its word on the
 * state alone, the same rule [com.kodraliu.localrock.shared.notify.RobotEvents] applies: only
 * the cleaning states and PAUSED count, so a robot sitting on its dock has no job.
 */
internal val VacuumStatus.jobActive: Boolean
    get() = if (inCleaning == null) {
        state in (CLEANING_STATES + setOf(VacuumStateCodes.PAUSED))
    } else {
        state in (CLEANING_STATES + MID_JOB_STATES + setOf(VacuumStateCodes.PAUSED)) && inCleaning != 0
    }

/** `in_cleaning` value reported while a job combines room segments and added extra zones. */
const val IN_CLEANING_SEGMENT_ZONE = 11

private val SKIPPABLE_STATES = setOf(
    VacuumStateCodes.CLEANING,
    VacuumStateCodes.SEGMENT_CLEANING,
    VacuumStateCodes.ZONED_CLEANING,
    VacuumStateCodes.PAUSED,
)

/** True when the user can skip the current room or zone in an active cleaning job. */
fun VacuumStatus.canSkipCurrentArea(supported: Boolean): Boolean =
    supported && jobActive && state in SKIPPABLE_STATES

/** True when the user can draw and queue extra zones during an active cleaning job. */
fun VacuumStatus.canAddExtraZones(supported: Boolean): Boolean =
    supported && jobActive && state != VacuumStateCodes.SPOT_CLEANING

/**
 * Derive the job progress for the current [status]. Pure, so it is testable without Compose.
 */
fun VacuumStatus.toCleanProgress(): CleanProgress {
    if (!jobActive) {
        return CleanProgress(percent = null, jobActive = false, phase = CleanProgress.Phase.Over)
    }
    val phase = when (state) {
        VacuumStateCodes.PAUSED -> CleanProgress.Phase.Paused
        in MID_JOB_STATES -> CleanProgress.Phase.Break
        in CLEANING_STATES -> CleanProgress.Phase.Cleaning
        else -> CleanProgress.Phase.Over
    }
    val percent = cleanPercent?.coerceIn(0, 100)
    return CleanProgress(percent = percent, jobActive = true, phase = phase)
}
