package com.kodraliu.localrock.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.uikit.LocalUIViewController
import platform.UIKit.UIUserInterfaceSizeClassRegular

// Read on every recomposition rather than remembered: a fold or rotation changes the window size,
// which recomposes the caller, and the trait collection has to be read fresh at that point.
@Composable
internal actual fun platformWindowLayout(widthDp: Float, heightDp: Float): WindowLayout? {
    val traits = LocalUIViewController.current.traitCollection
    val bar by ReservedAreas.bar.collectAsState()
    val hinge by ReservedAreas.hinge.collectAsState()
    return iosWindowLayout(
        regularWidth = traits.horizontalSizeClass == UIUserInterfaceSizeClassRegular,
        regularHeight = traits.verticalSizeClass == UIUserInterfaceSizeClassRegular,
        widthDp = widthDp,
        heightDp = heightDp,
        fold = hinge,
    ).copy(verticalBar = bar?.vertical)
}
