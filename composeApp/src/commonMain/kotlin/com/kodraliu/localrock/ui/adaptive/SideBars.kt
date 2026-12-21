package com.kodraliu.localrock.ui.adaptive

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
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
import androidx.compose.foundation.layout.union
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
    val systemBar by ReservedAreas.bar.collectAsState()
    val atStart = systemBar?.atStart == true
    val shown = host.bars.lastOrNull()?.takeIf { LocalWindowLayout.current.sideBars }
    val edge = if (atStart) WindowInsetsSides.Start else WindowInsetsSides.End
    val direction = LocalLayoutDirection.current
    val left = atStart == (direction == LayoutDirection.Ltr)
    val density = LocalDensity.current
    val size = LocalWindowInfo.current.containerSize
    val windowWidth = size.width / density.density
    val windowHeight = size.height / density.density
    val guide = systemBar?.frame?.takeIf { it.right <= windowWidth + 1 && it.bottom <= windowHeight + 1 }
    val insets = WindowInsets.safeDrawing
    val sidePx = if (left) insets.getLeft(density, direction) else insets.getRight(density, direction)
    val width = railWidthDp(guide, left, windowWidth, sidePx / density.density)
    val occlusions by ReservedAreas.occlusions.collectAsState()
    val rail = if (shown == null) 0f else width
    val bannerTop = topObstruction(occlusions, if (left) rail else 0f,
        if (left) windowWidth else windowWidth - rail, windowHeight)
    CompositionLocalProvider(LocalSideBarHost provides host, LocalBannerTop provides bannerTop) {
        // content stays at one place in the tree whether or not the rail shows, so it keeps its state.
        Row(modifier) {
            if (atStart && shown != null) BarRail(shown, atStart, width, guide)
            Box(
                Modifier.weight(1f)
                    .then(if (shown != null) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(edge)) else Modifier),
            ) { content() }
            if (!atStart && shown != null) BarRail(shown, atStart, width, guide)
        }
    }
}

@Composable
private fun BarRail(bar: SideBar, atStart: Boolean, width: Float, guide: Rect?) {
    // Buttons moved from a top bar keep its colors, so a dark bar (camera) keeps its light icons.
    // A screen's own rail content sits on the rail's own surface.
    val rail = bar.rail
    val colors = bar.colors.takeIf { rail == null }
    SideRail(atStart = atStart, widthDp = width, guide = guide, containerColor = colors?.containerColor, contentColor = colors?.actionIconContentColor) {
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

internal val LocalBannerTop = compositionLocalOf { 0f }

// The guide already includes system spacing. Reserve its strip exactly once.
internal fun railWidthDp(guide: Rect?, left: Boolean, windowWidth: Float, fallbackInset: Float): Float {
    val width = guide?.let { if (left) it.right else windowWidth - it.left }
    return if (width != null && width in 1f..(windowWidth / 2)) maxOf(56f, width)
    else maxOf(84f, fallbackInset)
}

// A camera island can float below the edge, with no status bar touching y=0.
internal fun topObstruction(covers: List<Rect>, left: Float, right: Float, height: Float): Float =
    covers.filter { it.right > left && it.left < right && it.top < height / 2 && it.bottom <= height }
        .maxOfOrNull { it.bottom.coerceAtLeast(0f) } ?: 0f

/**
 * Use the system bar guide when available. Elsewhere fall back to safe drawing insets.
 * The rail spans the window independently of the banner stack.
 */
@Composable
private fun SideRail(
    atStart: Boolean,
    widthDp: Float,
    guide: Rect?,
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
        val covered = topObstruction(occlusions.map { it.timesDensity(density.density) }, b.left, b.right, b.bottom)
        val start = maxOf(covered, (guide?.top ?: 0f) * density.density, safeTop)
        val belowFold = fold?.let { (it.bottom - b.top).coerceAtLeast(0f) } ?: 0f
        maxOf(start - b.top, belowFold)
    } ?: safeTop
    val divider = MaterialTheme.colorScheme.outlineVariant
    // The inset-width modifiers skip their child entirely for a zero inset.
    val direction = LocalLayoutDirection.current
    val left = atStart == (direction == LayoutDirection.Ltr)
    val bottom = if (guide == null) 0f else
        ((bounds?.bottom ?: 0f) / density.density - guide.bottom).coerceAtLeast(0f)
    Surface(
        color = containerColor ?: MaterialTheme.colorScheme.surfaceContainer,
        contentColor = contentColor ?: MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxHeight()
            .width(widthDp.dp)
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
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                    .union(WindowInsets(bottom = bottom.dp)))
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
 * A screen that passes [rail] supplies its own navigation and places the title in its content.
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
    // The compact map supplies a custom rail and places its title in the status card.
    if (rail == null) TopAppBar(title = title, modifier = modifier, colors = colors)
}
