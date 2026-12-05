package com.kodraliu.localrock.ui.adaptive

import kotlin.test.Test
import kotlin.test.assertEquals

class WindowLayoutTest {

    @Test
    fun two_pane_starts_at_600_dp_wide_and_500_dp_tall() {
        assertEquals(WindowLayout(false), windowLayoutFor(599.9f, 900f))
        assertEquals(WindowLayout(true), windowLayoutFor(600f, 900f))
        assertEquals(WindowLayout(false), windowLayoutFor(700f, 499.9f))
        assertEquals(WindowLayout(true), windowLayoutFor(700f, 500f))
    }

    @Test
    fun duo_form_factors_classify_by_window_size() {
        assertEquals(WindowLayout(false), windowLayoutFor(466f, 678f)) // Duo outer portrait
        assertEquals(WindowLayout(false), windowLayoutFor(678f, 466f)) // Duo outer landscape
        assertEquals(WindowLayout(true), windowLayoutFor(669f, 951f)) // Duo inner portrait
        assertEquals(WindowLayout(true), windowLayoutFor(951f, 669f)) // Duo inner landscape
    }

    @Test
    fun iphone_ipad_and_split_view_classify_by_window_size() {
        assertEquals(WindowLayout(false), windowLayoutFor(932f, 430f)) // iPhone landscape
        assertEquals(WindowLayout(true), windowLayoutFor(834f, 1194f)) // iPad 11" portrait
        assertEquals(WindowLayout(false), windowLayoutFor(320f, 1024f)) // iPad Split View narrow pane
    }

    // Size classes as Apple documents them for iPhone Duo: outer display like any iPhone,
    // inner display regular both ways.
    @Test
    fun duo_outer_display_puts_bars_at_the_side() {
        val portrait = iosWindowLayout(regularWidth = false, regularHeight = true, iPhoneDuo = true, widthDp = 466f, heightDp = 678f)
        val landscape = iosWindowLayout(regularWidth = false, regularHeight = false, iPhoneDuo = true, widthDp = 678f, heightDp = 466f)
        assertEquals(WindowLayout(twoPane = false, sideBars = true, splitView = false), portrait)
        assertEquals(WindowLayout(twoPane = false, sideBars = true, splitView = false), landscape)
    }

    @Test
    fun duo_inner_display_splits_and_keeps_horizontal_bars_only_in_portrait() {
        val portrait = iosWindowLayout(regularWidth = true, regularHeight = true, iPhoneDuo = true, widthDp = 669f, heightDp = 951f)
        val landscape = iosWindowLayout(regularWidth = true, regularHeight = true, iPhoneDuo = true, widthDp = 951f, heightDp = 669f)
        assertEquals(WindowLayout(twoPane = true, sideBars = false, splitView = true), portrait)
        assertEquals(WindowLayout(twoPane = true, sideBars = true, splitView = true), landscape)
    }

    @Test
    fun other_iphones_and_ipads_never_get_side_bars_or_the_split() {
        // Pro Max landscape is regular width but compact height: still one pane, as before.
        assertEquals(WindowLayout(false), iosWindowLayout(regularWidth = true, regularHeight = false, iPhoneDuo = false, widthDp = 932f, heightDp = 430f))
        assertEquals(WindowLayout(false), iosWindowLayout(regularWidth = false, regularHeight = true, iPhoneDuo = false, widthDp = 393f, heightDp = 852f))
        assertEquals(WindowLayout(true), iosWindowLayout(regularWidth = true, regularHeight = true, iPhoneDuo = false, widthDp = 1194f, heightDp = 834f))
    }
}
