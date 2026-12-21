package com.kodraliu.localrock.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil
import kotlin.math.max

/**
 * [bottom] at the bottom at its own height and [top] filling what is left above it. In laptop
 * pose (a horizontal fold across this layout) [top] ends at the fold and [bottom] stays below it,
 * as Apple asks for iPhone Duo: what is watched from a distance on top, the controls underneath.
 * Needs a bounded height.
 */
@Composable
fun AboveAndBelowFold(
    top: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fold = foldInWindowPx()?.takeIf { !it.isVerticalFold }
    var originY by remember { mutableStateOf<Float?>(null) }
    Layout(
        contents = listOf(top, bottom),
        modifier = modifier.onGloballyPositioned { originY = it.positionInWindow().y },
    ) { (topMeasurables, bottomMeasurables), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = Constraints(maxWidth = width, maxHeight = height)
        val bottomPlaceables = bottomMeasurables.map { it.measure(loose) }
        val bottomHeight = bottomPlaceables.maxOfOrNull { it.height } ?: 0
        val (topHeight, bottomY) = foldBands(height, bottomHeight, fold?.top, fold?.bottom, originY)
        val topPlaceables = topMeasurables.map { it.measure(Constraints.fixed(width, topHeight.coerceAtLeast(0))) }
        layout(width, height) {
            topPlaceables.forEach { it.place(0, 0) }
            bottomPlaceables.forEach { it.place(0, bottomY) }
        }
    }
}

/**
 * The top band's height and where the bottom band starts, in pixels of a layout [height] tall whose
 * top is at [originY] in the window. The fold only counts when it crosses the layout and leaves the
 * bottom band room below it.
 */
internal fun foldBands(height: Int, bottomHeight: Int, foldTopInWindow: Float?, foldBottomInWindow: Float?, originY: Float?): Pair<Int, Int> {
    val flat = (height - bottomHeight) to (height - bottomHeight)
    if (foldTopInWindow == null || foldBottomInWindow == null || originY == null) return flat
    val foldTop = (foldTopInWindow - originY).toInt()
    val foldBottom = ceil(foldBottomInWindow - originY).toInt()
    if (foldTop <= 0 || foldBottom + bottomHeight > height) return flat
    return foldTop to max(foldBottom, height - bottomHeight)
}

/**
 * [top] and [bottom] meeting at a horizontal fold (laptop pose), so nothing sits on the hinge: [top]
 * ends where the fold starts and [bottom] fills from where it ends. Without a fold across this layout
 * the two halves split it evenly. Needs a bounded height.
 */
@Composable
fun SplitAtFold(
    top: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fold = foldInWindowPx()?.takeIf { !it.isVerticalFold }
    var originY by remember { mutableStateOf<Float?>(null) }
    Layout(
        contents = listOf(top, bottom),
        modifier = modifier.onGloballyPositioned { originY = it.positionInWindow().y },
    ) { (topMeasurables, bottomMeasurables), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val (topHeight, bottomY) = splitAtFold(height, fold?.top, fold?.bottom, originY)
        val topPlaceables = topMeasurables.map { it.measure(Constraints.fixed(width, topHeight)) }
        val bottomPlaceables = bottomMeasurables.map { it.measure(Constraints.fixed(width, height - bottomY)) }
        layout(width, height) {
            topPlaceables.forEach { it.place(0, 0) }
            bottomPlaceables.forEach { it.place(0, bottomY) }
        }
    }
}

/** The top half's height and where the bottom half starts, in pixels of a layout [height] tall whose top is at [originY] in the window. */
internal fun splitAtFold(height: Int, foldTopInWindow: Float?, foldBottomInWindow: Float?, originY: Float?): Pair<Int, Int> {
    val even = height / 2 to height / 2
    if (foldTopInWindow == null || foldBottomInWindow == null || originY == null) return even
    val foldTop = (foldTopInWindow - originY).toInt()
    val foldBottom = ceil(foldBottomInWindow - originY).toInt()
    if (foldTop <= 0 || foldBottom >= height) return even
    return foldTop to foldBottom
}
