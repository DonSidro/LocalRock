package com.kodraliu.localrock.shared.quick

import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.vacuum.UNSAVED_MAP_FLAG
import com.kodraliu.localrock.shared.vacuum.VacuumStateCodes
import com.kodraliu.localrock.shared.vacuum.VacuumStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QuickActionPlansTest {

    private fun status(state: Int?, inCleaning: Int? = 0, mapFlag: Int? = null) =
        VacuumStatus(state = state, inCleaning = inCleaning, mapStatus = mapFlag?.let { (it shl 2) or 3 })

    @Test
    fun start_does_nothing_while_the_robot_cleans() {
        for (state in listOf(
            VacuumStateCodes.CLEANING,
            VacuumStateCodes.SPOT_CLEANING,
            VacuumStateCodes.ZONED_CLEANING,
            VacuumStateCodes.SEGMENT_CLEANING,
        )) {
            assertEquals(StartPlan.AlreadyCleaning, startPlan(status(state)), "state $state")
        }
    }

    @Test
    fun start_resumes_a_paused_job_of_the_same_kind() {
        assertEquals(StartPlan.Resume(1), startPlan(status(VacuumStateCodes.PAUSED, inCleaning = 1)))
        assertEquals(StartPlan.Resume(2), startPlan(status(VacuumStateCodes.PAUSED, inCleaning = 2)))
        assertEquals(StartPlan.Resume(3), startPlan(status(VacuumStateCodes.PAUSED, inCleaning = 3)))
        assertEquals(StartPlan.Resume(null), startPlan(status(VacuumStateCodes.PAUSED, inCleaning = null)))
    }

    @Test
    fun start_cleans_the_whole_loaded_map_otherwise() {
        assertEquals(StartPlan.FullClean(1), startPlan(status(VacuumStateCodes.CHARGING, mapFlag = 1)))
        assertEquals(StartPlan.FullClean(0), startPlan(status(VacuumStateCodes.IDLE, mapFlag = 0)))
        assertEquals(StartPlan.FullClean(0), startPlan(status(VacuumStateCodes.IDLE)))
        assertEquals(StartPlan.FullClean(0), startPlan(status(VacuumStateCodes.IDLE, mapFlag = UNSAVED_MAP_FLAG)))
        assertEquals(StartPlan.FullClean(null), startPlan(null))
    }

    @Test
    fun pause_is_sent_only_while_the_robot_is_out_on_a_job() {
        for (state in listOf(
            VacuumStateCodes.CLEANING,
            VacuumStateCodes.SEGMENT_CLEANING,
            VacuumStateCodes.STARTING,
            VacuumStateCodes.RETURNING_HOME,
            VacuumStateCodes.GOING_TO_TARGET,
        )) {
            assertTrue(shouldPause(status(state)), "state $state")
        }
        assertFalse(shouldPause(status(VacuumStateCodes.CHARGING)))
        assertFalse(shouldPause(status(VacuumStateCodes.PAUSED)))
        assertFalse(shouldPause(status(VacuumStateCodes.IDLE)))
        assertTrue(shouldPause(null))
        assertTrue(shouldPause(status(null)))
    }

    @Test
    fun dock_is_skipped_when_the_robot_is_home_or_on_its_way() {
        assertEquals(DockPlan.ALREADY_DOCKED, dockPlan(status(VacuumStateCodes.CHARGING)))
        assertEquals(DockPlan.ALREADY_DOCKED, dockPlan(status(VacuumStateCodes.CHARGING_COMPLETE)))
        assertEquals(DockPlan.ALREADY_GOING, dockPlan(status(VacuumStateCodes.RETURNING_HOME)))
        assertEquals(DockPlan.ALREADY_GOING, dockPlan(status(VacuumStateCodes.DOCKING)))
        assertEquals(DockPlan.SEND, dockPlan(status(VacuumStateCodes.CLEANING)))
        assertEquals(DockPlan.SEND, dockPlan(status(VacuumStateCodes.PAUSED, inCleaning = 1)))
        assertEquals(DockPlan.SEND, dockPlan(null))
        // On the dock but mid-job (e.g. recharging during a clean): sending it home ends the job.
        assertEquals(DockPlan.SEND, dockPlan(status(VacuumStateCodes.CHARGING, inCleaning = 1)))
    }

    @Test
    fun rooms_are_not_started_over_a_running_job() {
        assertTrue(busyForRooms(status(VacuumStateCodes.CLEANING)))
        assertTrue(busyForRooms(status(VacuumStateCodes.RETURNING_HOME)))
        assertFalse(busyForRooms(status(VacuumStateCodes.CHARGING)))
        assertFalse(busyForRooms(status(VacuumStateCodes.PAUSED)))
        assertFalse(busyForRooms(null))
    }

    @Test
    fun the_full_clean_order_drops_rooms_no_longer_on_the_map() {
        assertEquals(listOf(3, 1), fullCleanOrder(listOf(3, 9, 1), setOf(1, 2, 3)))
        assertEquals(listOf(3, 9, 1), fullCleanOrder(listOf(3, 9, 1), null))
        assertEquals(listOf(3, 9, 1), fullCleanOrder(listOf(3, 9, 1), emptySet()))
        assertEquals(emptyList(), fullCleanOrder(listOf(7), setOf(1)))
    }

    @Test
    fun unknown_segments_are_only_reported_against_a_known_map() {
        assertEquals(listOf(9), unknownSegments(listOf(1, 9), setOf(1, 2)))
        assertEquals(emptyList(), unknownSegments(listOf(1, 2), setOf(1, 2)))
        assertEquals(emptyList(), unknownSegments(listOf(1, 9), null))
    }

    private val a = Device(duid = "a", name = "Kitchen bot", localKey = "k")
    private val b = Device(duid = "b", name = "Upstairs", localKey = "k")
    private val unpaired = Device(duid = "u", name = "Shared", localKey = null)

    @Test
    fun a_named_robot_is_used_when_it_exists() {
        assertEquals(RobotPick.Found(b), pickRobot(listOf(a, b), "b", lastOpened = "a"))
        assertEquals(RobotPick.NotFound, pickRobot(listOf(a, b), "zzz", lastOpened = "a"))
        assertEquals(RobotPick.NotFound, pickRobot(listOf(a, unpaired), "u", lastOpened = null))
    }

    @Test
    fun without_a_name_the_last_opened_robot_wins_then_the_only_one() {
        assertEquals(RobotPick.Found(b), pickRobot(listOf(a, b), null, lastOpened = "b"))
        assertEquals(RobotPick.Found(a), pickRobot(listOf(a, unpaired), null, lastOpened = null))
        assertEquals(RobotPick.Found(a), pickRobot(listOf(a), null, lastOpened = "gone"))
        assertEquals(RobotPick.Ambiguous(listOf("Kitchen bot", "Upstairs")), pickRobot(listOf(a, b), null, lastOpened = "gone"))
        assertEquals(RobotPick.Ambiguous(listOf("Kitchen bot", "Upstairs")), pickRobot(listOf(a, b, unpaired), null, lastOpened = "u"))
        assertEquals(RobotPick.NoRobots, pickRobot(emptyList(), null, lastOpened = null))
        assertEquals(RobotPick.NoRobots, pickRobot(listOf(unpaired), null, lastOpened = "u"))
    }
}
