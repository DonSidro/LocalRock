package com.kodraliu.localrock.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIUserInterfaceSizeClass
import platform.posix.uname
import platform.posix.utsname

// shortcut: matches the first iPhone Duo's model identifier only; add later foldables' identifiers when they ship.
private const val IPHONE_DUO_MODEL = "iPhone19,4"

@OptIn(ExperimentalForeignApi::class)
private val isIPhoneDuo: Boolean by lazy {
    // On a device hw.machine is the model; the simulator reports the Mac's and names the model here.
    val simulated = NSProcessInfo.processInfo.environment["SIMULATOR_MODEL_IDENTIFIER"] as? String
    val model = simulated ?: memScoped {
        val info = alloc<utsname>()
        uname(info.ptr)
        info.machine.toKString()
    }
    model == IPHONE_DUO_MODEL
}

// Read on every recomposition rather than remembered: a fold or rotation changes the window size,
// which recomposes the caller, and the trait collection has to be read fresh at that point.
@Composable
internal actual fun platformWindowLayout(widthDp: Float, heightDp: Float): WindowLayout? {
    val traits = LocalUIViewController.current.traitCollection
    return iosWindowLayout(
        regularWidth = traits.horizontalSizeClass == UIUserInterfaceSizeClass.UIUserInterfaceSizeClassRegular,
        regularHeight = traits.verticalSizeClass == UIUserInterfaceSizeClass.UIUserInterfaceSizeClassRegular,
        iPhoneDuo = isIPhoneDuo,
        widthDp = widthDp,
        heightDp = heightDp,
    )
}
