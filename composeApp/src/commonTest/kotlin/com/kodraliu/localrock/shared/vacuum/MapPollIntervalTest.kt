package com.kodraliu.localrock.shared.vacuum

import kotlin.test.Test
import kotlin.test.assertEquals

class MapPollIntervalTest {
    @Test
    fun liveViewUsesTheFastRate() = assertEquals(1_200L, mapPollIntervalMs(live = true, normalMs = 8_000L))

    @Test
    fun otherwiseTheNormalRateApplies() = assertEquals(8_000L, mapPollIntervalMs(live = false, normalMs = 8_000L))

    @Test
    fun failedFetchRetriesQuicklyEvenAfterEarlierLoad() {
        assertEquals(VacuumRepository.MAP_RETRY_MS, mapPollNormalIntervalMs(loaded = false, lastFailed = false, active = false))
        assertEquals(VacuumRepository.MAP_RETRY_MS, mapPollNormalIntervalMs(loaded = true, lastFailed = true, active = false))
        assertEquals(VacuumRepository.MAP_FAST_POLL_MS, mapPollNormalIntervalMs(loaded = true, lastFailed = false, active = true))
        assertEquals(VacuumRepository.MAP_IDLE_POLL_MS, mapPollNormalIntervalMs(loaded = true, lastFailed = false, active = false))
    }
}
