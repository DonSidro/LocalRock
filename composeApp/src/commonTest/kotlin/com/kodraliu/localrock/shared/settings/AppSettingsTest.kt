package com.kodraliu.localrock.shared.settings

import com.kodraliu.localrock.shared.notify.WearPart
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class AppSettingsTest {

    private val storage = MapSettings()

    /** The settings as a fresh start of the app finds them. */
    private fun restarted() = AppSettings(storage)

    @Test
    fun told_parts_survive_a_restart_and_belong_to_one_robot() {
        restarted().setToldParts("d1", setOf(WearPart.FILTER, WearPart.SENSORS))
        assertEquals(setOf(WearPart.FILTER, WearPart.SENSORS), restarted().toldParts("d1"))
        assertEquals(emptySet(), restarted().toldParts("d2"))
    }

    @Test
    fun told_parts_can_be_emptied() {
        restarted().setToldParts("d1", setOf(WearPart.FILTER))
        restarted().setToldParts("d1", emptySet())
        assertEquals(emptySet(), restarted().toldParts("d1"))
    }

    @Test
    fun a_stored_part_this_version_does_not_know_is_ignored() {
        restarted().setToldParts("d1", setOf(WearPart.FILTER))
        val key = storage.keys.single { "d1" in it }
        storage.putString(key, storage.getString(key, "") + ",DUSTBIN")
        assertEquals(setOf(WearPart.FILTER), restarted().toldParts("d1"))
    }

    @Test
    fun maintenance_alerts_are_on_until_switched_off() {
        assertEquals(true, restarted().notifyParts.value)
        restarted().setNotifyParts(false)
        assertEquals(false, restarted().notifyParts.value)
    }
}
