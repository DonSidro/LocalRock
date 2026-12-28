package com.kodraliu.localrock.ui.vacuum

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.kodraliu.localrock.shared.vacuum.map.ParsedMap

/** Only changes of coordinate space or selected map invalidate a user's viewport. */
internal fun ParsedMap.viewportIdentity(scope: Any?): List<Any?> = listOf(
    scope, format, width, height, resolution, pixelOffsetLeft, pixelOffsetTop,
)

/**
 * The user's zoom (a multiple of the framed view) and pan (from the view's centre). It is held above the
 * compact and two-pane layouts so folding or unfolding keeps it. Because both are relative to the framed
 * view and its centre, a window that changes size keeps the zoom and the map point under the centre, and a
 * view the user has not moved (zoom 1, no pan) is framed afresh for the new size.
 */
internal class LiveMapViewport {
    var zoom by mutableStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    private var key: Any? = null

    /** Frames the view afresh when [newKey] (the map's identity and the view mode) is not the one it was framed for. */
    fun frameIfNeeded(newKey: Any?) {
        if (key == newKey) return
        key = newKey
        reset()
    }

    fun reset() {
        zoom = 1f
        pan = Offset.Zero
    }

    /**
     * Zooms by [zoomChange] about [anchor] (the fingers or the mouse cursor), so the map point under it
     * stays put, then moves the map by [panChange] pixels. [view] is the canvas size and [fit] the framed
     * view's pixels per pan unit at zoom 1, since the pan is kept in those units.
     */
    fun zoomAbout(anchor: Offset, zoomChange: Float, panChange: Offset, view: Size, fit: Float) {
        val newZoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val center = Offset(view.width / 2f, view.height / 2f)
        val panPx = pan * fit
        val moved = (anchor - center) - ((anchor - center) - panPx) * (newZoom / zoom) + panChange
        // Loose clamp so the plan can't be flung entirely out of reach.
        pan = Offset(
            moved.x.coerceIn(-view.width, view.width),
            moved.y.coerceIn(-view.height, view.height),
        ) / fit
        zoom = newZoom
    }

    companion object {
        const val MIN_ZOOM = 0.4f
        const val MAX_ZOOM = 8f
    }
}
