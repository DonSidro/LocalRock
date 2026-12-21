package com.kodraliu.localrock.ui.adaptive

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class FoldTest {

    @Test
    fun without_a_fold_the_bottom_band_sits_at_the_bottom() {
        assertEquals(800 to 800, foldBands(1000, 200, null, null, 0f))
        assertEquals(800 to 800, foldBands(1000, 200, 480f, 520f, null))
    }

    @Test
    fun laptop_pose_ends_the_top_band_at_the_fold_and_keeps_the_controls_below() {
        // Layout from y=100 to 1100 in the window, fold from 580 to 620: crosses at 480..520.
        assertEquals(480 to 800, foldBands(1000, 200, 580f, 620f, 100f))
        // Controls as tall as the space below the fold start right under it.
        assertEquals(480 to 520, foldBands(1000, 480, 580f, 620f, 100f)) // exactly fills the space below
    }

    @Test
    fun a_fold_outside_the_layout_or_without_room_for_the_controls_is_ignored() {
        assertEquals(800 to 800, foldBands(1000, 200, 50f, 90f, 100f)) // above it
        assertEquals(500 to 500, foldBands(1000, 500, 580f, 620f, 100f)) // controls would not fit below
    }

    @Test
    fun dialogs_move_to_the_trailing_half_in_book_pose() {
        val book = Rect(1000f, 0f, 1100f, 1600f) // window 2100 wide
        // Centre of the right half is 1600; centred dialog's centre is 1050, so 550 across.
        assertEquals(IntOffset(550, 0), offsetAwayFromFold(book, 2100, 1600, 400, 300))
        // A dialog wider than the half is moved only as far as the edge allows.
        assertEquals(IntOffset(250, 0), offsetAwayFromFold(book, 2100, 1600, 1600, 300))
    }

    @Test
    fun dialogs_move_to_the_lower_half_in_laptop_pose() {
        val laptop = Rect(0f, 700f, 2100f, 800f) // window 1500 tall
        assertEquals(IntOffset(0, 400), offsetAwayFromFold(laptop, 2100, 1500, 400, 300))
        assertEquals(IntOffset(0, 150), offsetAwayFromFold(laptop, 2100, 1500, 400, 1200))
    }

    @Test
    fun laptop_pose_halves_meet_at_the_fold_and_split_evenly_without_one() {
        assertEquals(500 to 500, splitAtFold(1000, null, null, 0f))
        // Layout from y=100, fold from 520 to 560 in the window: top ends at 420, bottom starts at 460.
        assertEquals(420 to 460, splitAtFold(1000, 520f, 560f, 100f))
        assertEquals(500 to 500, splitAtFold(1000, 50f, 90f, 100f)) // fold above the layout
    }

    @Test
    fun the_rail_starts_below_what_covers_the_top_of_its_edge() {
        // iPhone Duo outer display: vertical status bar 382..466 x 0..174, camera inside it.
        val covers = listOf(Rect(382f, 0f, 466f, 174f), Rect(400f, 29f, 437f, 66f))
        assertEquals(174f, topObstruction(covers, 382f, 466f, 678f))
        assertEquals(0f, topObstruction(covers, 0f, 382f, 678f)) // nothing over the other edge
        assertEquals(66f, topObstruction(covers.drop(1), 0f, 466f, 678f))
    }

    @Test
    fun bar_guide_replaces_the_fallback_inset_on_either_edge() {
        assertEquals(64f, railWidthDp(Rect(402f, 152f, 466f, 650f), false, 466f, 84f))
        assertEquals(64f, railWidthDp(Rect(0f, 152f, 64f, 650f), true, 466f, 84f))
        assertEquals(84f, railWidthDp(null, false, 466f, 0f))
    }

    @Test
    fun native_bar_placement_overrides_aspect_ratio() {
        val inner = iosWindowLayout(true, true, 669f, 951f, FoldBounds(334f, 0f, 335f, 951f, false))
        assertEquals(false, inner.copy(verticalBar = false).sideBars)
        val landscape = iosWindowLayout(true, true, 951f, 669f, null)
        assertEquals(true, landscape.copy(verticalBar = true).sideBars)
    }
}
