package com.kodraliu.localrock.ui.adaptive

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** A separating feature also includes flat dual-screen devices with a physical hinge. */
@Composable
internal actual fun platformWindowLayout(widthDp: Float, heightDp: Float): WindowLayout? {
    val activity = LocalActivity.current ?: return null
    val info by remember(activity) { WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) }.collectAsStateWithLifecycle(initialValue = null)
    val density = LocalDensity.current.density
    val fold = info?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull { it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL }
        ?.bounds
        ?.let { FoldBounds(it.left / density, it.top / density, it.right / density, it.bottom / density, folded = true) }
    return windowLayoutFor(widthDp, heightDp, fold)
}
