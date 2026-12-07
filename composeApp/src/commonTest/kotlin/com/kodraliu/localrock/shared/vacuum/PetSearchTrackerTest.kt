package com.kodraliu.localrock.shared.vacuum

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PetSearchTrackerTest {
    private val patrol = VacuumStateCodes.PATROLLING
    private val charging = VacuumStateCodes.CHARGING

    private fun started() = PetSearchTracker().also { it.start(0L) }

    @Test
    fun staysOnWhileDockedJustAfterStart() {
        val t = started()
        assertTrue(t.onState(charging, 1_000L))
    }

    @Test
    fun clearsAfterPatrollingEnds() {
        val t = started()
        assertTrue(t.onState(patrol, 5_000L))
        assertFalse(t.onState(VacuumStateCodes.RETURNING_HOME, 60_000L))
    }

    @Test
    fun clearsWhenDockedAfterGraceWithoutPatrolling() {
        val t = started()
        assertFalse(t.onState(charging, PetSearchTracker.DOCK_GRACE_MS))
    }

    @Test
    fun clearsOnTimeoutWhenNoPatrolIsSeen() {
        val t = started()
        assertTrue(t.onTick(PetSearchTracker.TIMEOUT_MS - 1))
        assertFalse(t.onTick(PetSearchTracker.TIMEOUT_MS))
    }

    @Test
    fun timeoutDoesNotCutAPatrolShort() {
        val t = started()
        t.onState(patrol, 10_000L)
        assertTrue(t.onTick(PetSearchTracker.TIMEOUT_MS * 2))
    }

    @Test
    fun laterPatrolIsNotLabelledAfterClear() {
        val t = started()
        t.onTick(PetSearchTracker.TIMEOUT_MS)
        assertFalse(t.onState(patrol, PetSearchTracker.TIMEOUT_MS + 1))
    }
}
