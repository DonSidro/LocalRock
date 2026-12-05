package com.kodraliu.localrock.ui.adaptive

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** The dp breakpoints, plus the fold while a foldable is half opened (book or laptop pose). */
@Composable
internal actual fun platformWindowLayout(widthDp: Float, heightDp: Float): WindowLayout? {
    val activity = LocalActivity.current ?: return null
    val info by remember(activity) { WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) }.collectAsState(null)
    val density = LocalDensity.current.density
    val fold = info?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull { it.state == FoldingFeature.State.HALF_OPENED }
        ?.bounds
        ?.let { FoldBounds(it.left / density, it.top / density, it.right / density, it.bottom / density, folded = true) }
    return windowLayoutFor(widthDp, heightDp, fold)
}
