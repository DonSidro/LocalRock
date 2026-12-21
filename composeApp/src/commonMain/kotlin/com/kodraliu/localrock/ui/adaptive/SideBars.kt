package com.kodraliu.localrock.ui.adaptive

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** One screen's bar buttons, shown in the side rail while that screen is on top. */
private class SideBar {
    var navigationIcon: @Composable () -> Unit by mutableStateOf({})
    var actions: @Composable RowScope.() -> Unit by mutableStateOf({})
    var rail: (@Composable ColumnScope.() -> Unit)? by mutableStateOf(null)
    var colors: TopAppBarColors? by mutableStateOf(null)
}

/** The newest screen wins: during a navigation both screens are briefly composed. */
private class SideBarHost {
    val bars = mutableStateListOf<SideBar>()
}

private val LocalSideBarHost = compositionLocalOf<SideBarHost?> { null }

/**
 * Lays out [content] with the top screen's bar buttons in a [SideRail] when [LocalWindowLayout] asks
 * for side bars (short windows, such as iPhone Duo's outer display). Otherwise it is just [content].
 */
@Composable
fun SideBarFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val host = remember { SideBarHost() }
    val atStart by ReservedAreas.barAtStart.collectAsState()
    val shown = host.bars.lastOrNull()?.takeIf { LocalWindowLayout.current.sideBars }
    val edge = if (atStart) WindowInsetsSides.Start else WindowInsetsSides.End
    CompositionLocalProvider(LocalSideBarHost provides host) {
        // content stays at one place in the tree whether or not the rail shows, so it keeps its state.
        Row(modifier) {
            if (atStart && shown != null) BarRail(shown, atStart = true)
            Box(
                Modifier.weight(1f)
                    .then(if (shown != null) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(edge)) else Modifier),
            ) { content() }
            if (!atStart && shown != null) BarRail(shown, atStart = false)
        }
    }
}

@Composable
private fun BarRail(bar: SideBar, atStart: Boolean) {
    // Buttons moved from a top bar keep its colors, so a dark bar (camera) keeps its light icons.
    // A screen's own rail content sits on the rail's own surface.
    val rail = bar.rail
    val colors = bar.colors.takeIf { rail == null }
    SideRail(atStart = atStart, containerColor = colors?.containerColor, contentColor = colors?.actionIconContentColor) {
        if (rail != null) {
            rail()
        } else {
            // actions are written for a top bar's RowScope; the Column underneath stacks them instead.
            Row(Modifier.verticalScroll(rememberScrollState())) {
                val row = this
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    bar.navigationIcon()
                    bar.actions(row)
                }
            }
        }
    }
}

private val RAIL_MIN_WIDTH = 84.dp

/**
 * A vertical toolbar on one window edge, as Apple asks for on iPhone Duo. It fills the strip the
 * system's vertical bar reserves (the safe-area inset on that edge, at least 84 dp), on a slightly
 * lighter surface with a 1 dp divider on its inner side. It starts below whatever covers the top of
 * that strip (the outer camera and the vertical status bar, as iOS reports them), below the fold in
 * laptop pose, and ends above the home indicator.
 */
@Composable
fun SideRail(
    atStart: Boolean = false,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    contentColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val occlusions by ReservedAreas.occlusions.collectAsState()
    val fold = foldInWindowPx()?.takeIf { !it.isVerticalFold }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val safeTop = WindowInsets.safeDrawing.getTop(density).toFloat()
    val topPx = bounds?.let { b ->
        val covered = occludedBelow(occlusions.map { it.timesDensity(density.density) }, b.left, b.right, b.top)
        val belowFold = fold?.let { (it.bottom - b.top).coerceAtLeast(0f) } ?: 0f
        maxOf(covered, belowFold, safeTop)
    } ?: safeTop
    val divider = MaterialTheme.colorScheme.outlineVariant
    // The inset-width modifiers skip their child entirely for a zero inset.
    val direction = LocalLayoutDirection.current
    val left = atStart == (direction == LayoutDirection.Ltr)
    val insets = WindowInsets.safeDrawing
    val sidePx = if (left) insets.getLeft(density, direction) else insets.getRight(density, direction)
    val railWidth = maxOf(RAIL_MIN_WIDTH, with(density) { sidePx.toDp() })
    Surface(
        color = containerColor ?: MaterialTheme.colorScheme.surfaceContainer,
        contentColor = contentColor ?: MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxHeight()
            .width(railWidth)
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .drawBehind {
                val x = if (left) size.width - 0.5f else 0.5f
                drawLine(divider, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            },
    ) {
        Column(
            Modifier
                .fillMaxHeight()
                .padding(top = with(density) { topPx.toDp() })
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

private fun Rect.timesDensity(d: Float) = Rect(left * d, top * d, right * d, bottom * d)

/**
 * [TopAppBar] that hands its buttons to the nearest [SideBarFrame] when the layout uses side bars,
 * keeping only the title at the top. Everywhere else it is a plain [TopAppBar].
 * A screen that passes [rail] fills the side rail itself, its back button included.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    rail: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val host = LocalSideBarHost.current
    if (host == null || !LocalWindowLayout.current.sideBars) {
        TopAppBar(title = title, modifier = modifier, navigationIcon = navigationIcon, actions = actions, colors = colors)
        return
    }
    val bar = remember { SideBar() }
    SideEffect {
        bar.navigationIcon = navigationIcon
        bar.actions = actions
        bar.rail = rail
        bar.colors = colors
    }
    DisposableEffect(host, bar) {
        host.bars.add(bar)
        onDispose { host.bars.remove(bar) }
    }
    TopAppBar(title = title, modifier = modifier, colors = colors)
}
