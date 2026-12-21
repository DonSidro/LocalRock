package com.kodraliu.localrock.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.kodraliu.localrock.shared.messages.MessageCenter
import com.kodraliu.localrock.shared.messages.MessageSeverity
import com.kodraliu.localrock.ui.messages.MessageBannerArea
import com.kodraliu.localrock.ui.vacuum.CompactMapLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
class RailLayoutTest {
    @Test
    fun foldedBannerDismissesOutsideCameraAndMapMeetsRail() {
        val messages = MessageCenter()
        messages.showBanner("test", "Robot offline", MessageSeverity.WARNING)
        val previous = ReservedAreas.bar.value
        var viewport = Rect.Zero
        var button = Rect.Zero
        var status = Rect.Zero
        val scene = ImageComposeScene(466, 678)
        try {
            ReservedAreas.setBar(true, false, 382.0, 174.0, 84.0, 480.0)
            ReservedAreas.setOcclusions(listOf(ReservedFrame(400.0, 29.0, 37.0, 37.0)))
            scene.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalWindowLayout provides WindowLayout(LayoutMode.CompactShort)) {
                        SideBarFrame(Modifier.fillMaxSize()) {
                            Column {
                                MessageBannerArea(messages)
                                AppTopBar(title = { Spacer(Modifier.height(64.dp)) }, rail = {
                                    Box(Modifier.size(48.dp).onGloballyPositioned { button = it.boundsInWindow() })
                                })
                                CompactMapLayout(
                                    map = { Box(it.onGloballyPositioned { viewport = it.boundsInWindow() }) },
                                    status = {
                                        Box(Modifier.fillMaxWidth().height(80.dp)
                                            .onGloballyPositioned { status = it.boundsInWindow() })
                                    },
                                )
                            }
                        }
                    }
                }
            }
            repeat(5) { scene.render(it * 16_000_000L).close() }
            assertEquals(382f, viewport.right)
            assertEquals(56f, viewport.top)
            assertTrue(button.top >= 174f)
            val dismiss = Offset(354f, 28f)
            scene.sendPointerEvent(PointerEventType.Press, dismiss)
            scene.sendPointerEvent(PointerEventType.Release, dismiss)
            repeat(4) { scene.render((it + 5) * 16_000_000L).close() }
            assertTrue(messages.banners.value.isEmpty())
            assertEquals(Rect(0f, 0f, 382f, 598f), viewport)
            assertEquals(viewport.bottom, status.top)
            assertEquals(678f, status.bottom)
        } finally {
            scene.close()
            ReservedAreas.bar.value = previous
            ReservedAreas.setOcclusions(emptyList())
        }
    }
}
