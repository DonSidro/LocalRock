package com.kodraliu.localrock.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

/**
 * @param twoPane a screen may show two panes side by side.
 * @param sideBars top and bottom bar buttons go in a vertical column at the side (iPhone Duo).
 * @param splitView the device list stays on screen beside the rest of the app (iOS, regular width).
 */
data class WindowLayout(
    val twoPane: Boolean,
    val sideBars: Boolean = false,
    val splitView: Boolean = false,
)

private const val TWO_PANE_MIN_WIDTH_DP = 600f
private const val TWO_PANE_MIN_HEIGHT_DP = 500f

fun windowLayoutFor(widthDp: Float, heightDp: Float): WindowLayout =
    WindowLayout(twoPane = widthDp >= TWO_PANE_MIN_WIDTH_DP && heightDp >= TWO_PANE_MIN_HEIGHT_DP)

/**
 * iOS follows Apple's size classes rather than a breakpoint. On iPhone Duo, bar buttons move to a
 * side column everywhere except the inner display held in portrait, which keeps horizontal bars.
 */
fun iosWindowLayout(
    regularWidth: Boolean,
    regularHeight: Boolean,
    iPhoneDuo: Boolean,
    widthDp: Float,
    heightDp: Float,
): WindowLayout {
    val regular = regularWidth && regularHeight
    return WindowLayout(
        twoPane = regular,
        sideBars = iPhoneDuo && !(regular && heightDp >= widthDp),
        splitView = regular && iPhoneDuo,
    )
}

/** The platform's own layout, or null to use [windowLayoutFor]. */
@Composable
internal expect fun platformWindowLayout(widthDp: Float, heightDp: Float): WindowLayout?

val LocalWindowLayout: ProvidableCompositionLocal<WindowLayout> =
    compositionLocalOf { WindowLayout(twoPane = false) }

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
