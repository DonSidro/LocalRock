package com.kodraliu.localrock.ui.adaptive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowLayoutTest {

    private val bookHinge = FoldBounds(320f, 0f, 350f, 951f, folded = true)
    private val laptopHinge = FoldBounds(0f, 320f, 951f, 350f, folded = true)
    private val flatHinge = FoldBounds(320f, 0f, 350f, 951f, folded = false)

    @Test
    fun two_pane_starts_at_600_dp_wide_and_500_dp_tall() {
        assertEquals(LayoutMode.Compact, windowLayoutFor(599.9f, 1000f).mode)
        assertEquals(LayoutMode.TwoPane, windowLayoutFor(600f, 900f).mode)
        assertEquals(LayoutMode.CompactShort, windowLayoutFor(700f, 499.9f).mode)
        assertEquals(LayoutMode.TwoPane, windowLayoutFor(700f, 500f).mode)
    }

    @Test
    fun short_windows_follow_the_aspect_ratio_not_the_device() {
        assertEquals(LayoutMode.CompactShort, windowLayoutFor(466f, 678f).mode) // Duo outer display, 1.46
        assertEquals(LayoutMode.CompactShort, windowLayoutFor(932f, 430f).mode) // phone in landscape
        assertEquals(LayoutMode.Compact, windowLayoutFor(393f, 852f).mode) // phone upright, 2.17
        assertEquals(LayoutMode.Compact, windowLayoutFor(320f, 1024f).mode) // iPad Split View narrow pane
        assertTrue(windowLayoutFor(466f, 678f).sideBars)
        assertFalse(windowLayoutFor(393f, 852f).sideBars)
    }

    @Test
    fun ios_uses_size_classes_for_two_panes() {
        // Pro Max landscape is regular width but compact height: one pane, with the side rail.
        assertEquals(LayoutMode.CompactShort, iosWindowLayout(true, false, 932f, 430f, null).mode)
        assertEquals(LayoutMode.Compact, iosWindowLayout(false, true, 393f, 852f, null).mode)
        assertEquals(LayoutMode.TwoPane, iosWindowLayout(true, true, 1194f, 834f, null).mode)
    }

    @Test
    fun duo_inner_display_uses_equal_panes_even_without_a_hinge() {
        assertTrue(iosWindowLayout(true, true, 669f, 951f, null).halfSplit) // Duo inner, no hinge reported
        assertTrue(iosWindowLayout(true, true, 951f, 669f, flatHinge).halfSplit) // flat, hinge reported
        assertFalse(iosWindowLayout(true, true, 744f, 1133f, null).halfSplit) // iPad mini
        assertFalse(iosWindowLayout(true, true, 1194f, 834f, null).halfSplit) // iPad 11"
    }

    @Test
    fun foldables_keep_the_side_rail_unfolded_but_ipads_and_laptop_pose_do_not() {
        assertTrue(iosWindowLayout(true, true, 669f, 951f, flatHinge).sideBars) // Duo inner
        assertTrue(windowLayoutFor(669f, 951f, bookHinge).sideBars) // book pose
        assertFalse(iosWindowLayout(true, true, 744f, 1133f, null).sideBars) // iPad mini
        assertFalse(windowLayoutFor(1280f, 800f).sideBars) // Android tablet
        assertFalse(windowLayoutFor(951f, 669f, laptopHinge).sideBars) // laptop pose has its own controls
    }

    @Test
    fun a_horizontal_fold_while_bent_is_tabletop_and_a_vertical_one_splits_at_the_hinge() {
        assertEquals(LayoutMode.Tabletop, windowLayoutFor(951f, 669f, laptopHinge).mode)
        assertTrue(windowLayoutFor(951f, 669f, laptopHinge).twoPane)
        val book = windowLayoutFor(669f, 951f, bookHinge)
        assertEquals(LayoutMode.TwoPane, book.mode)
        assertTrue(book.halfSplit)
        // A flat horizontal hinge is not laptop pose.
        assertEquals(LayoutMode.TwoPane, windowLayoutFor(951f, 669f, laptopHinge.copy(folded = false)).mode)
        // A stale fold outside a resized window is ignored.
        assertEquals(LayoutMode.CompactShort, windowLayoutFor(466f, 310f, laptopHinge).mode)
    }

    @Test
    fun android_foldables_and_tablets_keep_todays_side_pane_while_flat() {
        assertFalse(windowLayoutFor(673f, 841f).halfSplit) // a flat Android foldable reports no fold
        assertFalse(windowLayoutFor(1280f, 800f).halfSplit)
    }

    @Test
    fun separating_hinges_override_phone_breakpoints_and_disappear_on_resize() {
        val crease = FoldBounds(0f, 400f, 380f, 400f, folded = true)
        assertEquals(LayoutMode.Tabletop, windowLayoutFor(380f, 800f, crease).mode)
        assertEquals(LayoutMode.TwoPane, windowLayoutFor(580f, 800f, bookHinge).mode)
        assertEquals(windowLayoutFor(310f, 800f), windowLayoutFor(310f, 800f, bookHinge))
        assertEquals(windowLayoutFor(380f, 390f), windowLayoutFor(380f, 390f, crease))
    }
}
