package com.kodraliu.localrock.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

enum class LayoutMode {
    /** A phone held upright: one pane, bars at the top. */
    Compact,
    /** Compact width on a short window (iPhone Duo's outer display, phones in landscape): bars go in a side rail. */
    CompactShort,
    /** Room for two panes side by side. */
    TwoPane,
    /** Two-pane-sized and bent along a horizontal fold (laptop pose): watch on top, controls below. */
    Tabletop,
}

/**
 * Where a hinge is, in dp from the window's top-left. [folded] is true while the device is partly
 * folded; a flat device may still report its hinge, so panes can meet there.
 */
data class FoldBounds(val left: Float, val top: Float, val right: Float, val bottom: Float, val folded: Boolean) {
    val isHorizontal: Boolean get() = right - left > bottom - top
}

/**
 * @param foldBoundsDp the hinge in this window, or null when there is none.
 * @param halfSplit two panes split exactly in half (at the hinge when there is one), as on iPhone Duo's inner display.
 */
data class WindowLayout(
    val mode: LayoutMode,
    val foldBoundsDp: FoldBounds? = null,
    val halfSplit: Boolean = false,
) {
    val twoPane: Boolean get() = mode == LayoutMode.TwoPane || mode == LayoutMode.Tabletop

    /**
     * Toolbars go in a vertical rail at the side, so content keeps the height: on short windows, and
     * on a foldable's inner display (split at the hinge), as on its outer one. iPads and tablets keep top bars.
     */
    val sideBars: Boolean get() = mode == LayoutMode.CompactShort || (mode == LayoutMode.TwoPane && halfSplit)
}

private const val TWO_PANE_MIN_WIDTH_DP = 600f
private const val TWO_PANE_MIN_HEIGHT_DP = 500f

// Height ÷ width below this is short: iPhone Duo's outer display is 1.46, phones in landscape under 1,
// upright phones 1.78 and more.
private const val SHORT_MAX_ASPECT = 1.6f

// A two-pane window whose short side is under this is Duo-sized (inner display 669 dp; iPad mini 744 dp).
private const val HALF_SPLIT_MAX_SHORT_SIDE_DP = 720f

/** The dp fallback used where size classes are not available (Android). */
fun windowLayoutFor(widthDp: Float, heightDp: Float, fold: FoldBounds? = null): WindowLayout =
    layoutFor(widthDp >= TWO_PANE_MIN_WIDTH_DP && heightDp >= TWO_PANE_MIN_HEIGHT_DP, widthDp, heightDp, fold)

/** iOS follows Apple's size classes: regular both ways is two panes. */
fun iosWindowLayout(regularWidth: Boolean, regularHeight: Boolean, widthDp: Float, heightDp: Float, fold: FoldBounds?): WindowLayout {
    val layout = layoutFor(regularWidth && regularHeight, widthDp, heightDp, fold)
    val duoSized = minOf(widthDp, heightDp) < HALF_SPLIT_MAX_SHORT_SIDE_DP
    return if (layout.mode == LayoutMode.TwoPane && duoSized) layout.copy(halfSplit = true) else layout
}

private fun layoutFor(twoPaneSized: Boolean, widthDp: Float, heightDp: Float, reported: FoldBounds?): WindowLayout {
    // Drop stale coordinates while the window manager catches up after rotation or resizing.
    val fold = reported?.takeIf {
        if (it.isHorizontal) it.top > 0 && it.bottom < heightDp && it.left < widthDp && it.right > 0
        else it.left > 0 && it.right < widthDp && it.top < heightDp && it.bottom > 0
    }
    val mode = when {
        fold != null && fold.folded && fold.isHorizontal -> LayoutMode.Tabletop
        twoPaneSized || (fold != null && !fold.isHorizontal && fold.folded) -> LayoutMode.TwoPane
        heightDp < widthDp * SHORT_MAX_ASPECT -> LayoutMode.CompactShort
        else -> LayoutMode.Compact
    }
    val verticalHinge = mode == LayoutMode.TwoPane && fold != null && !fold.isHorizontal
    return WindowLayout(mode, fold, halfSplit = verticalHinge)
}

/** The platform's own layout, or null to use [windowLayoutFor]. */
@Composable
internal expect fun platformWindowLayout(widthDp: Float, heightDp: Float): WindowLayout?

val LocalWindowLayout: ProvidableCompositionLocal<WindowLayout> =
    compositionLocalOf { WindowLayout(LayoutMode.Compact) }

@Composable
fun ProvideWindowLayout(content: @Composable () -> Unit) {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current.density
    val widthDp = windowInfo.containerSize.width / density
    val heightDp = windowInfo.containerSize.height / density
    val layout = platformWindowLayout(widthDp, heightDp)
        ?: remember(widthDp, heightDp) { windowLayoutFor(widthDp, heightDp) }
    CompositionLocalProvider(LocalWindowLayout provides layout, content = content)
}
