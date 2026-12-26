package com.kodraliu.localrock.shared.quick

import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.model.Scene
import com.kodraliu.localrock.shared.model.SceneRunResult
import com.kodraliu.localrock.shared.mqtt.MqttClientException
import com.kodraliu.localrock.shared.vacuum.RobotCommandException
import com.kodraliu.localrock.shared.vacuum.RobotSilentException
import com.kodraliu.localrock.shared.vacuum.VacuumStateCodes
import com.kodraliu.localrock.shared.vacuum.VacuumStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.TimeMark

@OptIn(ExperimentalCoroutinesApi::class)
class QuickActionsTest {

    private class FakeLink(var status: VacuumStatus? = null) : RobotLink {
        val sent = mutableListOf<String>()
        val asked = mutableListOf<String>()
        var mapping: Map<Int, Long>? = mapOf(1 to 101L, 2 to 102L, 3 to 103L)
        var sequence: List<Int> = emptyList()
        var fail: Map<String, Throwable> = emptyMap()
        var hang: Set<String> = emptySet()

        /** A link that died while the app slept: it swallows what is sent, or throws [deadError]. */
        var dead = false
        var deadError: Throwable? = null
        var closed = 0

        private suspend fun record(name: String) {
            asked += name
            if (dead) deadError?.let { throw it }
            if (dead || name in hang) withTimeout(10_000) { awaitCancellation() }
            fail[name]?.let { throw it }
            sent += name
        }

        override suspend fun status(): VacuumStatus? { record("get_status"); return status }
        override suspend fun start() = record("app_start")
        override suspend fun pause() = record("app_pause")
        override suspend fun dock() = record("app_charge")
        override suspend fun resumeZoned() = record("resume_zoned_clean")
        override suspend fun resumeSegments() = record("resume_segment_clean")
        override suspend fun cleanSegments(segmentIds: List<Int>, repeat: Int) =
            record("app_segment_clean $segmentIds x$repeat")
        override suspend fun roomMapping(): Map<Int, Long>? { record("get_room_mapping"); return mapping }
        override suspend fun cleanSequence(): List<Int> { record("get_clean_sequence"); return sequence }
        override suspend fun setCleanSequence(order: List<Int>) = record("set_clean_sequence $order")
        override suspend fun close() { closed++ }
    }

    private class FakeHost(val link: FakeLink = FakeLink()) : QuickActionHost {
        override var isSignedIn = true
        override var isDemo = false
        override var lastOpenedDuid: String? = null
        var loaded = listOf(Device("a", "Rocky", localKey = "k"))
        var onServer = loaded
        var refreshes = 0
        var connectError: Throwable? = null
        var renewals = 0
        var devicesError: Throwable? = null
        val connected = mutableListOf<String>()
        var saved: Map<Pair<String, Int>, List<Int>> = emptyMap()
        var scenes = listOf(Scene(id = 7, name = "Kitchen first"), Scene(id = 8, name = "Off", enabled = false))
        var scenesError: Throwable? = null
        var runResult = SceneRunResult(status = "started")
        val ran = mutableListOf<Long>()
        var rooms = mapOf(101L to "Kitchen", 102L to "Hall")
        var openLinks = 0
        var maxOpenLinks = 0

        override suspend fun devices(refresh: Boolean): List<Device> {
            devicesError?.let { throw it }
            if (refresh) { refreshes++; loaded = onServer }
            return loaded
        }

        override suspend fun renewLink(since: TimeMark) {
            renewals++
            link.dead = false
        }

        override suspend fun connect(device: Device): RobotLink {
            connectError?.let { throw it }
            connected += device.duid
            maxOpenLinks = maxOf(maxOpenLinks, ++openLinks)
            return object : RobotLink by link {
                override suspend fun close() { openLinks--; link.close() }
            }
        }

        override suspend fun roomNames() = rooms
        override fun savedCleanOrder(duid: String, mapFlag: Int) = saved[duid to mapFlag].orEmpty()
        override suspend fun routines(duid: String): List<Scene> { scenesError?.let { throw it }; return scenes }
        override suspend fun runRoutine(sceneId: Long): SceneRunResult { ran += sceneId; return runResult }
    }

    private fun docked(mapFlag: Int = 0) = VacuumStatus(
        state = VacuumStateCodes.CHARGING, inCleaning = 0, mapStatus = (mapFlag shl 2) or 3,
    )

    private val cleaning = VacuumStatus(state = VacuumStateCodes.CLEANING, inCleaning = 1)
    private fun paused(inCleaning: Int?) = VacuumStatus(state = VacuumStateCodes.PAUSED, inCleaning = inCleaning)

    private suspend fun QuickActions.run(action: QuickAction, duid: String? = null) = run(QuickActionRequest(action, duid))

    // ---- Start ----

    @Test
    fun start_from_the_dock_sends_app_start_and_closes_the_session() = runTest {
        val host = FakeHost(FakeLink(docked()))
        val result = QuickActions(host).run(QuickAction.Start)
        assertEquals(QuickActionResult.Done("Rocky started cleaning."), result)
        assertEquals(listOf("get_status", "app_start"), host.link.sent)
        assertEquals(1, host.link.closed)
    }

    @Test
    fun start_applies_the_saved_room_order_of_the_loaded_map() = runTest {
        val host = FakeHost(FakeLink(docked(mapFlag = 1)).apply { sequence = listOf(1, 2, 3) })
        host.saved = mapOf(("a" to 1) to listOf(3, 9, 1, 2), ("a" to 0) to listOf(2, 1))
        QuickActions(host).run(QuickAction.Start)
        assertEquals(
            listOf("get_status", "get_room_mapping", "get_clean_sequence", "set_clean_sequence [3, 1, 2]", "app_start"),
            host.link.sent,
        )
    }

    @Test
    fun start_leaves_the_order_alone_when_it_already_matches_or_none_is_saved() = runTest {
        val matching = FakeHost(FakeLink(docked()).apply { sequence = listOf(2, 1) })
        matching.saved = mapOf(("a" to 0) to listOf(2, 1))
        QuickActions(matching).run(QuickAction.Start)
        assertEquals(listOf("get_status", "get_room_mapping", "get_clean_sequence", "app_start"), matching.link.sent)

        val none = FakeHost(FakeLink(docked()))
        QuickActions(none).run(QuickAction.Start)
        assertEquals(listOf("get_status", "app_start"), none.link.sent)
    }

    @Test
    fun a_refused_room_order_still_starts_the_clean() = runTest {
        val link = FakeLink(docked()).apply {
            fail = mapOf("set_clean_sequence [2, 1]" to RobotCommandException("set_clean_sequence", JsonObject(mapOf("code" to JsonPrimitive(-1)))))
        }
        val host = FakeHost(link).apply { saved = mapOf(("a" to 0) to listOf(2, 1)) }
        assertEquals(QuickActionResult.Done("Rocky started cleaning."), QuickActions(host).run(QuickAction.Start))
        assertEquals("app_start", link.sent.last())
    }

    @Test
    fun start_with_an_unknown_state_skips_the_order_and_starts() = runTest {
        val host = FakeHost(FakeLink(status = null)).apply { saved = mapOf(("a" to 0) to listOf(2, 1)) }
        QuickActions(host).run(QuickAction.Start)
        assertEquals(listOf("get_status", "app_start"), host.link.sent)
    }

    @Test
    fun start_while_cleaning_sends_nothing() = runTest {
        val host = FakeHost(FakeLink(cleaning))
        val result = QuickActions(host).run(QuickAction.Start)
        assertEquals(QuickActionResult.AlreadyDone("Rocky is already cleaning."), result)
        assertTrue(result.succeeded)
        assertEquals(listOf("get_status"), host.link.sent)
    }

    @Test
    fun start_while_paused_resumes_the_same_kind_of_job() = runTest {
        for ((inCleaning, command) in listOf(1 to "app_start", 2 to "resume_zoned_clean", 3 to "resume_segment_clean")) {
            val host = FakeHost(FakeLink(paused(inCleaning)))
            assertEquals(QuickActionResult.Done("Rocky is cleaning again."), QuickActions(host).run(QuickAction.Start))
            assertEquals(listOf("get_status", command), host.link.sent, "in_cleaning $inCleaning")
        }
    }

    @Test
    fun a_paused_job_of_an_unknown_kind_is_not_guessed_at() = runTest {
        val host = FakeHost(FakeLink(paused(inCleaning = 0)))
        val result = QuickActions(host).run(QuickAction.Start)
        assertIs<QuickActionResult.Failed>(result)
        assertEquals(listOf("get_status"), host.link.sent)
        assertEquals(1, host.link.closed)
    }

    // ---- Pause / Dock ----

    @Test
    fun pause_is_sent_while_cleaning_and_skipped_on_the_dock() = runTest {
        val busy = FakeHost(FakeLink(cleaning))
        assertEquals(QuickActionResult.Done("Rocky paused."), QuickActions(busy).run(QuickAction.Pause))
        assertEquals(listOf("get_status", "app_pause"), busy.link.sent)

        val idle = FakeHost(FakeLink(docked()))
        assertEquals(QuickActionResult.AlreadyDone("Rocky isn't cleaning."), QuickActions(idle).run(QuickAction.Pause))
        assertEquals(listOf("get_status"), idle.link.sent)
    }

    @Test
    fun dock_is_sent_unless_the_robot_is_home_or_heading_there() = runTest {
        val out = FakeHost(FakeLink(cleaning))
        assertEquals(QuickActionResult.Done("Rocky is going back to its dock."), QuickActions(out).run(QuickAction.Dock))
        assertEquals(listOf("get_status", "app_charge"), out.link.sent)

        val home = FakeHost(FakeLink(docked()))
        assertEquals(QuickActionResult.AlreadyDone("Rocky is already on its dock."), QuickActions(home).run(QuickAction.Dock))

        val going = FakeHost(FakeLink(VacuumStatus(state = VacuumStateCodes.RETURNING_HOME)))
        assertEquals(
            QuickActionResult.AlreadyDone("Rocky is already on its way to the dock."),
            QuickActions(going).run(QuickAction.Dock),
        )
        assertEquals(listOf("get_status"), going.link.sent)
    }

    // ---- Rooms ----

    @Test
    fun one_room_is_cleaned_without_touching_the_order() = runTest {
        val host = FakeHost(FakeLink(docked()))
        val result = QuickActions(host).run(QuickAction.CleanRooms(listOf(2)))
        assertEquals(QuickActionResult.Done("Rocky is cleaning the room."), result)
        assertEquals(listOf("get_status", "get_room_mapping", "app_segment_clean [2] x1"), host.link.sent)
    }

    @Test
    fun several_rooms_are_cleaned_in_the_order_picked() = runTest {
        val host = FakeHost(FakeLink(docked()).apply { sequence = listOf(1, 2, 3) })
        val result = QuickActions(host).run(QuickAction.CleanRooms(listOf(3, 1)))
        assertEquals(QuickActionResult.Done("Rocky is cleaning 2 rooms."), result)
        assertEquals(
            listOf(
                "get_status", "get_room_mapping", "get_clean_sequence",
                "set_clean_sequence [3, 1, 2]", "app_segment_clean [3, 1] x1",
            ),
            host.link.sent,
        )
    }

    @Test
    fun a_room_picked_twice_is_cleaned_once_in_its_first_place() = runTest {
        val host = FakeHost(FakeLink(docked()).apply { sequence = listOf(1, 2, 3) })
        val result = QuickActions(host).run(QuickAction.CleanRooms(listOf(2, 1, 2)))
        assertEquals(QuickActionResult.Done("Rocky is cleaning 2 rooms."), result)
        assertEquals("app_segment_clean [2, 1] x1", host.link.sent.last())

        val single = FakeHost(FakeLink(docked()))
        QuickActions(single).run(QuickAction.CleanRooms(listOf(3, 3)))
        assertEquals(listOf("get_status", "get_room_mapping", "app_segment_clean [3] x1"), single.link.sent)
    }

    @Test
    fun rooms_missing_from_the_current_map_are_refused() = runTest {
        val host = FakeHost(FakeLink(docked()))
        val result = QuickActions(host).run(QuickAction.CleanRooms(listOf(1, 42)))
        assertEquals(QuickActionResult.Reason.UNKNOWN_ROOMS, (result as QuickActionResult.Failed).reason)
        assertEquals(listOf("get_status", "get_room_mapping"), host.link.sent)
    }

    @Test
    fun rooms_are_cleaned_when_the_map_cannot_be_read() = runTest {
        val unreadable = FakeHost(FakeLink(docked()).apply { mapping = null })
        assertTrue(QuickActions(unreadable).run(QuickAction.CleanRooms(listOf(42))).succeeded)

        val failing = FakeHost(FakeLink(docked()).apply { fail = mapOf("get_room_mapping" to RobotSilentException("get_room_mapping")) })
        assertTrue(QuickActions(failing).run(QuickAction.CleanRooms(listOf(42))).succeeded)
        assertEquals("app_segment_clean [42] x1", failing.link.sent.last())
    }

    @Test
    fun rooms_are_not_started_over_a_running_job() = runTest {
        val host = FakeHost(FakeLink(cleaning))
        val result = QuickActions(host).run(QuickAction.CleanRooms(listOf(1)))
        assertEquals(QuickActionResult.Reason.BUSY, (result as QuickActionResult.Failed).reason)
        assertEquals(listOf("get_status"), host.link.sent)
    }

    // ---- Routines ----

    @Test
    fun a_routine_runs_on_the_server_without_a_robot_session() = runTest {
        val host = FakeHost()
        val result = QuickActions(host).run(QuickAction.RunRoutine(7))
        assertEquals(QuickActionResult.Done("\"Kitchen first\" started"), result)
        assertEquals(listOf(7L), host.ran)
        assertEquals(emptyList(), host.connected)
    }

    @Test
    fun a_deleted_routine_is_not_run() = runTest {
        val host = FakeHost()
        val result = QuickActions(host).run(QuickAction.RunRoutine(99))
        assertEquals(QuickActionResult.Reason.UNKNOWN_ROUTINE, (result as QuickActionResult.Failed).reason)
        assertEquals(emptyList(), host.ran)
    }

    @Test
    fun a_routine_is_still_run_when_the_list_cannot_be_loaded() = runTest {
        val host = FakeHost().apply { scenesError = IllegalStateException("HTTP 500") }
        assertEquals(QuickActionResult.Done("\"The routine\" started"), QuickActions(host).run(QuickAction.RunRoutine(7)))
        assertEquals(listOf(7L), host.ran)
    }

    @Test
    fun a_routine_the_server_refuses_is_a_failure_with_its_reason() = runTest {
        val host = FakeHost().apply {
            runResult = SceneRunResult(accepted = false, status = "routine_in_progress", activeSceneName = "Evening")
        }
        val result = QuickActions(host).run(QuickAction.RunRoutine(7))
        assertEquals(
            QuickActionResult.Failed(QuickActionResult.Reason.FAILED, "\"Evening\" is still running. Run it again to stop it first."),
            result,
        )
    }

    // ---- Picking the robot ----

    @Test
    fun the_named_robot_is_used_even_when_another_was_opened_last() = runTest {
        val host = FakeHost(FakeLink(docked())).apply {
            loaded = listOf(Device("a", "Rocky", localKey = "k"), Device("b", "Upstairs", localKey = "k"))
            lastOpenedDuid = "a"
        }
        QuickActions(host).run(QuickAction.Dock, duid = "b")
        assertEquals(listOf("b"), host.connected)
    }

    @Test
    fun with_two_robots_and_no_hint_the_user_is_asked_to_choose() = runTest {
        val host = FakeHost().apply {
            loaded = listOf(Device("a", "Rocky", localKey = "k"), Device("b", "Upstairs", localKey = "k"))
            onServer = loaded
        }
        val result = QuickActions(host).run(QuickAction.Start)
        assertEquals(QuickActionResult.Reason.CHOOSE_ROBOT, (result as QuickActionResult.Failed).reason)
        assertTrue("Rocky, Upstairs" in result.message)
        assertEquals(emptyList(), host.connected)

        host.lastOpenedDuid = "b"
        QuickActions(host).run(QuickAction.Pause)
        assertEquals(listOf("b"), host.connected)
    }

    @Test
    fun a_cold_start_loads_the_robots_from_the_server() = runTest {
        val host = FakeHost(FakeLink(docked())).apply { onServer = loaded; loaded = emptyList() }
        assertTrue(QuickActions(host).run(QuickAction.Start).succeeded)
        assertEquals(1, host.refreshes)
    }

    @Test
    fun a_robot_added_since_the_last_load_is_found_after_a_refresh() = runTest {
        val host = FakeHost(FakeLink(docked())).apply { onServer = loaded + Device("new", "Fresh", localKey = "k") }
        assertTrue(QuickActions(host).run(QuickAction.Dock, duid = "new").succeeded)
        assertEquals(listOf("new"), host.connected)
        assertEquals(1, host.refreshes)
    }

    @Test
    fun a_robot_that_is_gone_is_reported_as_such() = runTest {
        val host = FakeHost()
        val result = QuickActions(host).run(QuickAction.Start, duid = "gone")
        assertEquals(QuickActionResult.Reason.ROBOT_NOT_FOUND, (result as QuickActionResult.Failed).reason)
    }

    @Test
    fun an_empty_home_is_reported() = runTest {
        val host = FakeHost().apply { loaded = emptyList(); onServer = emptyList() }
        val result = QuickActions(host).run(QuickAction.Start)
        assertEquals(QuickActionResult.Reason.NO_ROBOTS, (result as QuickActionResult.Failed).reason)
    }

    // ---- Refusals before anything is sent ----

    @Test
    fun nothing_is_sent_when_signed_out_or_in_demo_mode() = runTest {
        val signedOut = FakeHost().apply { isSignedIn = false }
        assertEquals(
            QuickActionResult.Reason.NOT_SIGNED_IN,
            (QuickActions(signedOut).run(QuickAction.Start) as QuickActionResult.Failed).reason,
        )
        val demo = FakeHost().apply { isDemo = true }
        assertEquals(QuickActionResult.Reason.DEMO, (QuickActions(demo).run(QuickAction.RunRoutine(7)) as QuickActionResult.Failed).reason)
        assertEquals(emptyList(), signedOut.connected + demo.connected)
        assertEquals(emptyList(), demo.ran)
        assertEquals(emptyList(), QuickActions(signedOut).routines(null))
    }

    // ---- Failures ----

    @Test
    fun an_unreachable_server_is_worded_for_the_user() = runTest {
        val host = FakeHost().apply { connectError = MqttClientException("MQTT link is down") }
        val result = QuickActions(host).run(QuickAction.Start)
        assertEquals(QuickActionResult.Reason.UNREACHABLE, (result as QuickActionResult.Failed).reason)
    }

    @Test
    fun a_failing_device_list_is_a_failure_not_a_crash() = runTest {
        val host = FakeHost().apply {
            loaded = emptyList()
            onServer = emptyList()
        }
        val throwing = object : QuickActionHost by host {
            override suspend fun devices(refresh: Boolean): List<Device> = throw IllegalStateException("Server did not return a home id")
        }
        val result = QuickActions(throwing).run(QuickAction.Start)
        assertEquals(
            QuickActionResult.Failed(QuickActionResult.Reason.FAILED, "Server did not return a home id"),
            result,
        )
    }

    @Test
    fun a_silent_robot_is_reported_and_the_session_closed() = runTest {
        val link = FakeLink(docked()).apply { fail = mapOf("get_status" to RobotSilentException("get_status")) }
        val host = FakeHost(link)
        val result = QuickActions(host).run(QuickAction.Start)
        assertEquals(
            QuickActionResult.Failed(QuickActionResult.Reason.ROBOT_SILENT, "Rocky didn't answer. Is it switched on and on Wi-Fi?"),
            result,
        )
        assertEquals(1, link.closed)
    }

    @Test
    fun a_command_timeout_inside_the_session_is_a_silent_robot() = runTest {
        val link = FakeLink(docked())
        val host = FakeHost(link)
        val timingOut = object : QuickActionHost by host {
            override suspend fun connect(device: Device): RobotLink = object : RobotLink by link {
                override suspend fun start() { withTimeout(10) { awaitCancellation() } }
            }
        }
        val result = QuickActions(timingOut).run(QuickAction.Start)
        assertEquals(QuickActionResult.Reason.ROBOT_SILENT, (result as QuickActionResult.Failed).reason)
    }

    // ---- A link that died while the app was asleep ----

    @Test
    fun a_link_that_swallows_the_first_question_is_renewed_and_the_robot_asked_again() = runTest {
        val host = FakeHost(FakeLink(docked()).apply { dead = true })
        assertEquals(QuickActionResult.Done("Rocky started cleaning."), QuickActions(host).run(QuickAction.Start))
        assertEquals(listOf("get_status", "app_start"), host.link.sent)
        assertEquals(1, host.renewals)
        assertEquals(1, host.link.closed)
        assertTrue(currentTime < 5_000, "took $currentTime ms")
    }

    @Test
    fun a_link_that_drops_on_the_first_question_is_renewed_too() = runTest {
        val host = FakeHost(FakeLink(cleaning).apply { dead = true; deadError = MqttClientException("MQTT disconnected") })
        assertEquals(QuickActionResult.Done("Rocky paused."), QuickActions(host).run(QuickAction.Pause))
        assertEquals(1, host.renewals)
    }

    @Test
    fun the_room_list_survives_a_dead_link() = runTest {
        val host = FakeHost(FakeLink().apply { dead = true })
        assertEquals(3, QuickActions(host).rooms("a").size)
        assertEquals(1, host.renewals)
    }

    @Test
    fun a_working_link_is_left_alone() = runTest {
        val host = FakeHost(FakeLink(docked()))
        QuickActions(host).run(QuickAction.Start)
        QuickActions(host).rooms("a")
        assertEquals(0, host.renewals)
    }

    @Test
    fun a_robot_that_is_off_is_asked_twice_and_then_reported() = runTest {
        val link = FakeLink(docked()).apply { hang = setOf("get_status") }
        val result = QuickActions(FakeHost(link)).run(QuickAction.Start)
        assertEquals(QuickActionResult.Reason.ROBOT_SILENT, (result as QuickActionResult.Failed).reason)
        assertEquals(listOf("get_status", "get_status"), link.asked)
    }

    @Test
    fun a_command_is_never_sent_twice() = runTest {
        for (error in listOf(MqttClientException("MQTT disconnected"), RobotSilentException("app_start"))) {
            val link = FakeLink(docked()).apply { fail = mapOf("app_start" to error) }
            val host = FakeHost(link)
            assertIs<QuickActionResult.Failed>(QuickActions(host).run(QuickAction.Start))
            assertEquals(listOf("get_status", "app_start"), link.asked)
            assertEquals(0, host.renewals)
        }
    }

    // ---- A server that can't be reached ----

    private val unreachable = "Can't reach your LocalRock server. Are you on your home network?"

    @Test
    fun a_network_error_is_worded_for_the_user() = runTest {
        val error = IOException("Exception in http request: Error Domain=NSURLErrorDomain Code=-1004 UserInfo={...}")
        val list = FakeHost().apply { devicesError = error }
        assertEquals(
            QuickActionResult.Failed(QuickActionResult.Reason.UNREACHABLE, unreachable),
            QuickActions(list).run(QuickAction.Start),
        )
        val routines = FakeHost().apply { scenesError = error }
        assertEquals(
            QuickActionResult.Failed(QuickActionResult.Reason.UNREACHABLE, unreachable),
            QuickActions(routines).run(QuickAction.RunRoutine(7)),
        )
        assertEquals(emptyList(), routines.ran)
    }

    @Test
    fun a_server_that_never_answers_is_given_up_on_well_before_the_limit() = runTest {
        val host = FakeHost()
        val hanging = object : QuickActionHost by host {
            override suspend fun devices(refresh: Boolean): List<Device> = awaitCancellation()
        }
        assertEquals(
            QuickActionResult.Failed(QuickActionResult.Reason.UNREACHABLE, unreachable),
            QuickActions(hanging).run(QuickAction.Start),
        )
        assertTrue(currentTime <= 10_000, "took $currentTime ms")
    }

    @Test
    fun the_picker_lists_word_their_failures_for_the_user() = runTest {
        val noServer = QuickActions(FakeHost().apply { devicesError = IOException("Code=-1004"); scenesError = devicesError })
        assertEquals(unreachable, assertFailsWith<QuickActionException> { noServer.robots() }.message)
        assertEquals(unreachable, assertFailsWith<QuickActionException> { noServer.rooms("a") }.message)
        assertEquals(unreachable, assertFailsWith<QuickActionException> { noServer.routines("a") }.message)
    }

    @Test
    fun a_refused_command_carries_the_robot_s_reason() = runTest {
        val refusal = RobotCommandException("app_charge", JsonObject(mapOf("code" to JsonPrimitive(-10007), "message" to JsonPrimitive("invalid status"))))
        val link = FakeLink(cleaning).apply { fail = mapOf("app_charge" to refusal) }
        val result = QuickActions(FakeHost(link)).run(QuickAction.Dock)
        assertEquals(QuickActionResult.Failed(QuickActionResult.Reason.ROBOT_REFUSED, refusal.message!!), result)
        assertEquals(1, link.closed)
    }

    @Test
    fun the_whole_action_gives_up_in_time_for_siri() = runTest {
        val link = FakeLink(docked()).apply { hang = setOf("app_start") }
        val host = FakeHost(link)
        val result = QuickActions(host, timeoutMs = 1_000).run(QuickAction.Start)
        assertEquals(QuickActionResult.Reason.TIMED_OUT, (result as QuickActionResult.Failed).reason)
        assertEquals(1, link.closed)
    }

    @Test
    fun actions_take_turns_on_the_robot() = runTest {
        val link = FakeLink(docked())
        val host = FakeHost(link)
        val slow = object : QuickActionHost by host {
            override suspend fun connect(device: Device): RobotLink {
                val inner = host.connect(device)
                return object : RobotLink by inner {
                    override suspend fun status(): VacuumStatus? { delay(100); return inner.status() }
                }
            }
        }
        val actions = QuickActions(slow)
        val first = async { actions.run(QuickAction.Dock) }
        val second = async { actions.run(QuickAction.Pause) }
        first.await(); second.await()
        assertEquals(1, host.maxOpenLinks)
        assertEquals(2, link.closed)
    }

    // ---- Picker lists ----

    @Test
    fun robots_lists_only_robots_the_app_can_talk_to() = runTest {
        val host = FakeHost().apply {
            loaded = listOf(Device("a", "Rocky", localKey = "k"), Device("s", "Shared", localKey = null))
        }
        assertEquals(listOf(QuickRobot("a", "Rocky")), QuickActions(host).robots())
    }

    @Test
    fun rooms_are_named_as_in_the_app_and_sorted_by_segment() = runTest {
        val link = FakeLink().apply { mapping = mapOf(3 to 103L, 1 to 101L, 2 to 102L) }
        val host = FakeHost(link)
        assertEquals(
            listOf(QuickRoom("a", 1, "Kitchen"), QuickRoom("a", 2, "Hall"), QuickRoom("a", 3, "Room 3")),
            QuickActions(host).rooms(null),
        )
        assertEquals(1, link.closed)
    }

    @Test
    fun rooms_are_empty_for_an_unreadable_map() = runTest {
        assertEquals(emptyList(), QuickActions(FakeHost(FakeLink().apply { mapping = null })).rooms("a"))
    }

    @Test
    fun a_picker_without_a_robot_to_ask_says_why() = runTest {
        suspend fun reason(host: FakeHost, duid: String? = null) =
            assertFailsWith<QuickActionException> { QuickActions(host).rooms(duid) }.message

        val two = listOf(Device("a", "Rocky", localKey = "k"), Device("b", "Upstairs", localKey = "k"))
        assertEquals(
            "Which robot? Choose one of Rocky, Upstairs, or open it once in LocalRock.",
            reason(FakeHost().apply { loaded = two; onServer = two }),
        )
        assertEquals("That robot is no longer in LocalRock.", reason(FakeHost(), duid = "gone"))

        val signedOut = FakeHost().apply { isSignedIn = false }
        assertEquals("Open LocalRock and sign in first.", reason(signedOut))
        assertEquals("Open LocalRock and sign in first.", assertFailsWith<QuickActionException> { QuickActions(signedOut).robots() }.message)
        val demo = FakeHost().apply { isDemo = true }
        assertTrue("demo mode" in assertFailsWith<QuickActionException> { QuickActions(demo).robots() }.message!!)
    }

    @Test
    fun rooms_report_an_unreachable_robot_to_the_caller() = runTest {
        val link = FakeLink().apply { fail = mapOf("get_room_mapping" to RobotSilentException("get_room_mapping")) }
        val error = assertFailsWith<QuickActionException> { QuickActions(FakeHost(link)).rooms("a") }
        assertEquals("The robot didn't answer. Is it switched on and on Wi-Fi?", error.message)
        assertEquals(1, link.closed)
    }

    @Test
    fun routines_list_only_enabled_ones() = runTest {
        assertEquals(listOf(QuickRoutine("a", 7, "Kitchen first")), QuickActions(FakeHost()).routines("a"))
    }
}
