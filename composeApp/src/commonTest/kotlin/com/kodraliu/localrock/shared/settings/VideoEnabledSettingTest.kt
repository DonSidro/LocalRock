package com.kodraliu.localrock.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Product Info switch drives this setting; video stays off until someone turns it on. */
class VideoEnabledSettingTest {

    @Test
    fun video_is_off_by_default() {
        assertFalse(AppSettings(MapSettings()).videoEnabled.value)
    }

    @Test
    fun the_switch_persists_and_can_be_turned_off_again() {
        val store = MapSettings()
        val settings = AppSettings(store)
        settings.setVideoEnabled(true)
        assertTrue(settings.videoEnabled.value)
        assertTrue(AppSettings(store).videoEnabled.value)
        settings.setVideoEnabled(false)
        assertFalse(AppSettings(store).videoEnabled.value)
    }
}
