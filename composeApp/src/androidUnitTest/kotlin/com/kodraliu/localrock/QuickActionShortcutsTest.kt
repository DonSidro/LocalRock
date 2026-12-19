package com.kodraliu.localrock

import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.core.content.pm.ShortcutManagerCompat
import com.kodraliu.localrock.shared.quick.QuickAction
import com.kodraliu.localrock.shared.quick.QuickActionLink
import com.kodraliu.localrock.shared.quick.QuickActionRequest
import com.kodraliu.localrock.shared.quick.QuickRoutine
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuickActionShortcutsTest {

    private val context get() = RuntimeEnvironment.getApplication() as LocalRockApp
    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun xml(path: String) = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(File(path))

    private fun Element.android(name: String) = getAttributeNS(androidNs, name)

    @Test
    fun every_static_shortcut_targets_the_quick_action_activity_with_a_valid_link() {
        val shortcuts = xml("src/androidMain/res/xml/shortcuts.xml").getElementsByTagName("shortcut")
        val requests = (0 until shortcuts.length).map { i ->
            val shortcut = shortcuts.item(i) as Element
            assertTrue(shortcut.android("icon").startsWith("@drawable/"), "icon of ${shortcut.android("shortcutId")}")
            assertTrue(shortcut.android("shortcutShortLabel").startsWith("@string/"))
            val intent = shortcut.getElementsByTagName("intent").item(0) as Element
            assertEquals(Intent.ACTION_VIEW, intent.android("action"))
            assertEquals("com.kodraliu.localrock", intent.android("targetPackage"))
            assertEquals(QuickActionActivity::class.java.name, intent.android("targetClass"))
            assertNotNull(QuickActionLink.parse(intent.android("data")), intent.android("data"))
        }
        assertEquals(
            listOf(QuickAction.Start, QuickAction.Pause, QuickAction.Dock),
            requests.map { it!!.action },
        )
    }

    @Test
    fun the_quick_action_activity_is_not_exported() {
        val activities = xml("src/androidMain/AndroidManifest.xml").getElementsByTagName("activity")
        val quick = (0 until activities.length).map { activities.item(it) as Element }
            .single { it.android("name") == ".QuickActionActivity" }
        assertEquals("false", quick.android("exported"))
        assertEquals("@android:style/Theme.NoDisplay", quick.android("theme"))
    }

    @Test
    fun only_view_intents_with_a_quick_action_link_are_accepted() {
        val link = "localrock://quick?do=dock&duid=d1"
        assertEquals(
            QuickActionRequest(QuickAction.Dock, "d1"),
            quickActionRequestFrom(Intent(Intent.ACTION_VIEW, Uri.parse(link))),
        )
        assertNull(quickActionRequestFrom(Intent(Intent.ACTION_MAIN, Uri.parse(link))))
        assertNull(quickActionRequestFrom(Intent(Intent.ACTION_VIEW)))
        assertNull(quickActionRequestFrom(Intent(Intent.ACTION_VIEW, Uri.parse("localrock://quick?do=nuke"))))
        assertNull(quickActionRequestFrom(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/?do=start"))))
        assertNull(quickActionRequestFrom(null))
    }

    @Test
    fun a_built_intent_opens_the_quick_action_activity_and_reads_back() {
        val request = QuickActionRequest(QuickAction.RunRoutine(42), "d1")
        val intent = quickActionIntent(context, request)
        assertEquals(QuickActionActivity::class.java.name, intent.component?.className)
        assertEquals(request, quickActionRequestFrom(intent))
    }

    private fun routines(n: Int) = (1..n).map { QuickRoutine("d1", it.toLong(), "Routine $it") }

    @Test
    fun routine_shortcuts_run_their_routine_on_their_robot() {
        val shortcuts = routineShortcuts(context, listOf(QuickRoutine("d1", 7, "Kitchen first, then the hall and stairs")))
        val shortcut = shortcuts.single()
        assertEquals("routine_d1_7", shortcut.id)
        assertEquals("Kitchen first, then the h", shortcut.shortLabel.toString())
        assertEquals("Kitchen first, then the hall and stairs", shortcut.longLabel.toString())
        assertEquals(QuickActionRequest(QuickAction.RunRoutine(7), "d1"), quickActionRequestFrom(shortcut.intent))
    }

    @Test
    fun routine_shortcuts_are_capped_and_ranked_in_order() {
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)
        val shortcuts = routineShortcuts(context, routines(10))
        assertEquals(minOf(MAX_ROUTINE_SHORTCUTS, max - 3), shortcuts.size)
        assertEquals(shortcuts.indices.toList(), shortcuts.map { it.rank })
        assertEquals(listOf("Routine 1", "Routine 2"), shortcuts.take(2).map { it.shortLabel.toString() })
    }

    @Test
    fun publishing_replaces_the_routine_shortcuts_and_an_empty_list_clears_them() {
        publishRoutineShortcuts(context, routines(2))
        assertEquals(setOf("routine_d1_1", "routine_d1_2"), ShortcutManagerCompat.getDynamicShortcuts(context).map { it.id }.toSet())
        publishRoutineShortcuts(context, listOf(QuickRoutine("d2", 9, "Other robot")))
        assertEquals(listOf("routine_d2_9"), ShortcutManagerCompat.getDynamicShortcuts(context).map { it.id })
        publishRoutineShortcuts(context, emptyList())
        assertEquals(emptyList(), ShortcutManagerCompat.getDynamicShortcuts(context))
    }

    @Test
    fun the_activity_closes_at_once_and_ignores_a_bad_link() {
        val activity = Robolectric.buildActivity(
            QuickActionActivity::class.java,
            Intent(Intent.ACTION_VIEW, Uri.parse("localrock://quick?do=nuke")),
        ).create().get()
        assertTrue(activity.isFinishing)
        assertNull(ShadowToast.getLatestToast())
    }

    @Test
    fun a_shortcut_tapped_while_signed_out_says_so() {
        val activity = Robolectric.buildActivity(
            QuickActionActivity::class.java,
            quickActionIntent(context, QuickActionRequest(QuickAction.Start)),
        ).create().get()
        assertTrue(activity.isFinishing)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Open LocalRock and sign in first.", ShadowToast.getTextOfLatestToast())
        assertEquals(2, ShadowToast.shownToastCount())
    }
}
