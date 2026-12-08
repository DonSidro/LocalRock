package com.kodraliu.localrock.shared.vacuum

import kotlin.test.Test
import kotlin.test.assertEquals

class MapPollIntervalTest {
    @Test
    fun liveViewUsesTheFastRate() = assertEquals(1_200L, mapPollIntervalMs(live = true, normalMs = 8_000L))

    @Test
    fun otherwiseTheNormalRateApplies() = assertEquals(8_000L, mapPollIntervalMs(live = false, normalMs = 8_000L))
}
