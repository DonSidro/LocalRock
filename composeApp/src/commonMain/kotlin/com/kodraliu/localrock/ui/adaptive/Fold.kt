package com.kodraliu.localrock.ui.adaptive

import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlin.math.min
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where a folding screen's hinge is while the device is partly folded, in points (dp) from the
 * window's top-left, margins included. Null while flat or closed, and always on Android.
 * The iOS host (`DuoHostController.swift`) feeds it from iOS 27.1's reserved regions.
 */
object ReservedAreas {
    private val _fold = MutableStateFlow<Rect?>(null)
    val fold: StateFlow<Rect?> = _fold.asStateFlow()

    fun setFold(x: Double, y: Double, width: Double, height: Double) {
        _fold.value = Rect(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat())
    }

    fun clearFold() {
        _fold.value = null
    }
}

/** The fold in pixels of the window, or null when there is none. */
@Composable
fun foldInWindowPx(): Rect? {
    val fold by ReservedAreas.fold.collectAsState()
    val density = LocalDensity.current.density
    return fold?.let { Rect(it.left * density, it.top * density, it.right * density, it.bottom * density) }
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
