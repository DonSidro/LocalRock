package com.kodraliu.localrock.ui.adaptive

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInWindow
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
import androidx.compose.foundation.layout.plus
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

/** One screen's bar buttons, shown in the side column while that screen is on top. */
private class SideBar {
    var navigationIcon: @Composable () -> Unit by mutableStateOf({})
    var actions: @Composable RowScope.() -> Unit by mutableStateOf({})
    var colors: TopAppBarColors? by mutableStateOf(null)
}

/** The newest screen wins: during a navigation both screens are briefly composed. */
private class SideBarHost {
    val bars = mutableStateListOf<SideBar>()
}

private val LocalSideBarHost = compositionLocalOf<SideBarHost?> { null }

/**
 * Lays out [content] with a vertical column of bar buttons on one edge when [LocalWindowLayout]
 * asks for side bars, as Apple places them on iPhone Duo. Otherwise it is just [content].
 * [onStart] puts the column on the leading edge, for a pane on the left of a split view.
 */
@Composable
fun SideBarFrame(onStart: Boolean = false, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val host = remember { SideBarHost() }
    val bar = host.bars.lastOrNull()
    val edge = if (onStart) WindowInsetsSides.Start else WindowInsetsSides.End
    val shown = bar.takeIf { LocalWindowLayout.current.sideBars }
    CompositionLocalProvider(LocalSideBarHost provides host) {
        // content stays at one place in the tree whether or not the column shows, so it keeps its state.
        Row(modifier) {
            if (onStart && shown != null) SideColumn(shown, edge)
            Box(
                Modifier.weight(1f)
                    .then(if (shown != null) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(edge)) else Modifier),
            ) { content() }
            if (!onStart && shown != null) SideColumn(shown, edge)
        }
    }
}

@Composable
private fun SideColumn(bar: SideBar, edge: WindowInsetsSides) {
    // Same colors as the top bar it stands in for, so a dark bar (camera) keeps its light icons.
    val colors = bar.colors
    // Laptop pose: Apple puts interactive elements on the lower half, so the buttons start below the fold.
    val fold = foldInWindowPx()?.takeIf { !it.isVerticalFold }
    var originY by remember { mutableStateOf<Float?>(null) }
    val belowFold = with(LocalDensity.current) {
        val y = originY
        if (fold == null || y == null) 0.dp else (fold.bottom - y).coerceAtLeast(0f).toDp()
    }
    Surface(
        color = colors?.containerColor ?: MaterialTheme.colorScheme.surface,
        contentColor = colors?.actionIconContentColor ?: MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxHeight().onGloballyPositioned { originY = it.positionInWindow().y },
    ) {
        // actions are written for a top bar's RowScope; the Column underneath stacks them instead.
        Row(Modifier.padding(top = belowFold).windowInsetsPadding(WindowInsets.safeDrawing.only(edge + WindowInsetsSides.Vertical))) {
            val row = this
            Column(Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                bar.navigationIcon()
                bar.actions(row)
            }
        }
    }
}

/**
 * [TopAppBar] that hands its buttons to the nearest [SideBarFrame] when the layout uses side bars,
 * keeping only the title at the top. Everywhere else it is a plain [TopAppBar].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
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
        bar.colors = colors
    }
    DisposableEffect(host, bar) {
        host.bars.add(bar)
        onDispose { host.bars.remove(bar) }
    }
    TopAppBar(title = title, modifier = modifier, colors = colors)
}
