package com.kodraliu.localrock.shared.vacuum

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MapPollIntervalTest {
    @Test
    fun liveViewUsesTheFastRate() = assertEquals(1_200L, mapPollIntervalMs(live = true, normalMs = 8_000L))

    @Test
    fun otherwiseTheNormalRateApplies() = assertEquals(8_000L, mapPollIntervalMs(live = false, normalMs = 8_000L))

    @Test
    fun switching_to_live_view_uses_elapsed_time() = runTest {
        val live = MutableStateFlow(false)
        launch { delay(900); live.value = true }
        awaitMapPoll(live, 60_000L, testScheduler.timeSource)
        assertEquals(1_200L, testScheduler.currentTime)
    }

    @Test
    fun leaving_live_view_cancels_the_short_timer() = runTest {
        val live = MutableStateFlow(true)
        launch { delay(500); live.value = false }
        awaitMapPoll(live, 8_000L, testScheduler.timeSource)
        assertEquals(8_000L, testScheduler.currentTime)
    }

    @Test
    fun updated_battery_does_not_replay_a_cleared_error() = runTest {
        val first = mapOf<Int, JsonElement>(120 to JsonPrimitive(9))
        val changes = flowOf(emptyMap(), first, first + (122 to JsonPrimitive(55))).changedFields().toList()
        assertEquals(2, changes.size)
        val afterPoll = VacuumStatus(errorCode = 0).applyDpsPush(changes.last())
        assertEquals(0, afterPoll.errorCode)
        assertEquals(55, afterPoll.battery)
    }

    @Test
    fun malformed_status_field_does_not_stop_future_updates() {
        val status = VacuumStatus(battery = 40).applyDpsPush(mapOf(122 to JsonObject(emptyMap()), 121 to JsonPrimitive(3)))
        assertEquals(40, status.battery)
        assertEquals(3, status.state)
    }
}
