package com.kodraliu.localrock.ui.adaptive

import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.padding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
class RailLayoutTest {
    @Test
    fun foldedBannerDismissesOutsideCameraAndMapMeetsRail() {
        val messages = MessageCenter()
        repeat(5) { messages.showBanner("robot$it", "Robot $it " + "Long warning ".repeat(20), MessageSeverity.WARNING) }
        val previous = ReservedAreas.bar.value
        var viewport = Rect.Zero
        var button = Rect.Zero
        var status = Rect.Zero
        var alert = Rect.Zero
        val scene = ImageComposeScene(466, 678)
        try {
            ReservedAreas.setBar(true, false, 382.0, 174.0, 84.0, 480.0)
            ReservedAreas.setOcclusions(listOf(ReservedFrame(400.0, 29.0, 37.0, 37.0)))
            scene.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalWindowLayout provides WindowLayout(LayoutMode.CompactShort)) {
                        SideBarFrame(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize()) {
                                Scaffold(topBar = {
                                    AppTopBar(title = { Spacer(Modifier.height(64.dp)) }, rail = {
                                        Box(Modifier.size(48.dp).onGloballyPositioned { button = it.boundsInWindow() })
                                    })
                                }) { padding ->
                                    AboveAndBelowFold(
                                        top = { Box(Modifier.fillMaxSize().onGloballyPositioned { viewport = it.boundsInWindow() }) },
                                        bottom = {
                                            Box(Modifier.fillMaxWidth().height(80.dp)
                                                .onGloballyPositioned { status = it.boundsInWindow() })
                                        },
                                        modifier = Modifier.fillMaxSize().padding(padding),
                                    )
                                }
                                MessageBannerArea(messages, Modifier.onGloballyPositioned { alert = it.boundsInWindow() })
                            }
                        }
                    }
                }
            }
            repeat(5) { scene.render(it * 16_000_000L).close() }
            assertEquals(382f, viewport.right)
            assertEquals(64f, viewport.top) // Only the Duo title takes layout space.
            assertTrue(alert.height <= 64f)
            assertTrue(alert.right <= 382f)
            assertTrue(button.top >= 174f)
            val dismiss = Offset(346f, 32f)
            scene.sendPointerEvent(PointerEventType.Press, dismiss)
            scene.sendPointerEvent(PointerEventType.Release, dismiss)
            repeat(4) { scene.render((it + 5) * 16_000_000L).close() }
            assertEquals(4, messages.banners.value.size)
            assertEquals(Rect(0f, 64f, 382f, 598f), viewport)
            assertEquals(viewport.bottom, status.top)
            assertEquals(678f, status.bottom)
        } finally {
            scene.close()
            ReservedAreas.bar.value = previous
            ReservedAreas.setOcclusions(emptyList())
        }
    }
}
