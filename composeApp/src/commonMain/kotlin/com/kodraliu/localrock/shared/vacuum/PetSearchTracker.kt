package com.kodraliu.localrock.shared.vacuum

/** Decides how long a pet search started by this app counts as running. Times are monotonic milliseconds. */
internal class PetSearchTracker {
    private var startedAt = 0L
    private var seenPatrolling = false
    var active = false
        private set

    fun start(nowMs: Long) {
        startedAt = nowMs
        seenPatrolling = false
        active = true
    }

    /** Feeds a robot state; returns the new [active] value. */
    fun onState(state: Int?, nowMs: Long): Boolean {
        if (!active) return false
        when {
            state == VacuumStateCodes.PATROLLING -> seenPatrolling = true
            seenPatrolling -> active = false
            state in DOCKED && nowMs - startedAt >= DOCK_GRACE_MS -> active = false
        }
        return active
    }

    /** Clears the flag when no patrol showed up in time. */
    fun onTick(nowMs: Long): Boolean {
        if (active && !seenPatrolling && nowMs - startedAt >= TIMEOUT_MS) active = false
        return active
    }

    companion object {
        const val TIMEOUT_MS = 120_000L
        const val DOCK_GRACE_MS = 20_000L
        private val DOCKED = setOf(VacuumStateCodes.CHARGING, VacuumStateCodes.CHARGING_COMPLETE)
    }
}
