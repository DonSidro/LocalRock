package com.kodraliu.localrock.shared.messages

import kotlin.test.Test
import kotlin.test.assertEquals

class MessageCenterTest {

    @Test
    fun signing_out_drops_only_the_banners_about_robots() {
        val center = MessageCenter()
        center.showBanner(MessageCenter.BANNER_MQTT, "Offline", MessageSeverity.ERROR)
        center.showBanner(MessageCenter.wornPartsBanner("d1"), "S8: Maintenance due: filter", MessageSeverity.WARNING, openDuid = "d1")
        center.dismissRobotBanners()
        assertEquals(listOf(MessageCenter.BANNER_MQTT), center.banners.value.map { it.key })
    }
}
