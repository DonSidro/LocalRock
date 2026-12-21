package com.kodraliu.localrock.ui.adaptive

import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlin.math.min
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the iOS host (`DuoHostController.swift`) learns from UIKit that Compose Multiplatform does not
 * expose yet: iPhone Duo's hinge (iOS 27.1 division regions), what covers the window (occlusion
 * regions: the outer camera and the vertical status bar) and which edge holds the vertical bar.
 * All in points (dp) from the window's top-left. Android reports its fold through WindowManager instead.
 */
object ReservedAreas {
    private val _hinge = MutableStateFlow<FoldBounds?>(null)
    val hinge: StateFlow<FoldBounds?> = _hinge.asStateFlow()

    private val _occlusions = MutableStateFlow<List<Rect>>(emptyList())
    val occlusions: StateFlow<List<Rect>> = _occlusions.asStateFlow()

    internal val bar = MutableStateFlow<SystemBar?>(null)

    fun setHinge(x: Double, y: Double, width: Double, height: Double, folded: Boolean) {
        _hinge.value = FoldBounds(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat(), folded)
    }

    fun clearHinge() {
        _hinge.value = null
    }

    fun setOcclusions(frames: List<ReservedFrame>) {
        _occlusions.value = frames.map { Rect(it.x.toFloat(), it.y.toFloat(), (it.x + it.width).toFloat(), (it.y + it.height).toFloat()) }
    }

    fun setBar(vertical: Boolean, atStart: Boolean, x: Double, y: Double, width: Double, height: Double) {
        val frame = if (vertical && width > 0 && height > 0) {
            Rect(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat())
        } else null
        bar.value = SystemBar(vertical, atStart, frame)
    }
}

/** Null until UIKit reports a placement. A horizontal placement explicitly disables the rail. */
internal data class SystemBar(val vertical: Boolean, val atStart: Boolean, val frame: Rect?)

/** A rect handed over from Swift, which cannot build Compose's own Rect. */
class ReservedFrame(val x: Double, val y: Double, val width: Double, val height: Double)

/** The fold in pixels of the window while the device is partly folded, or null. */
@Composable
fun foldInWindowPx(): Rect? {
    val fold = LocalWindowLayout.current.foldBoundsDp?.takeIf { it.folded } ?: return null
    val density = LocalDensity.current.density
    return Rect(fold.left * density, fold.top * density, fold.right * density, fold.bottom * density)
}

/** The hinge in pixels of the window, flat or folded, or null. */
@Composable
fun hingeInWindowPx(): Rect? {
    val fold = LocalWindowLayout.current.foldBoundsDp ?: return null
    val density = LocalDensity.current.density
    return Rect(fold.left * density, fold.top * density, fold.right * density, fold.bottom * density)
}

/** Book pose: the hinge runs top to bottom, splitting left from right. */
val Rect.isVerticalFold: Boolean get() = height > width

/**
 * For a dialog the window centres: on a partly folded iPhone Duo, moves it off the hinge, to the
 * trailing half in book pose (where Apple puts alerts) or the lower half in laptop pose, and never
 * past the window's edge. Does nothing without a fold.
 */
@Composable
fun Modifier.awayFromFold(): Modifier {
    val fold = foldInWindowPx() ?: return this
    val window = LocalWindowInfo.current.containerSize
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.place(offsetAwayFromFold(fold, window.width, window.height, placeable.width, placeable.height))
        }
    }
}

/** How far to move a window-centred box of [width] x [height] off [fold]; all in window pixels. */
internal fun offsetAwayFromFold(fold: Rect, windowWidth: Int, windowHeight: Int, width: Int, height: Int): IntOffset {
    val dx = if (fold.isVerticalFold) min((fold.right + windowWidth) / 2f - windowWidth / 2f, (windowWidth - width) / 2f) else 0f
    val dy = if (fold.isVerticalFold) 0f else min((fold.bottom + windowHeight) / 2f - windowHeight / 2f, (windowHeight - height) / 2f)
    return IntOffset(dx.coerceAtLeast(0f).roundToInt(), dy.coerceAtLeast(0f).roundToInt())
}
