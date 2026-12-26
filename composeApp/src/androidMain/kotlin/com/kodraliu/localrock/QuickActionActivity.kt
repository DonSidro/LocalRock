package com.kodraliu.localrock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.kodraliu.localrock.shared.quick.QuickAction
import com.kodraliu.localrock.shared.quick.QuickActionLink
import com.kodraliu.localrock.shared.quick.QuickActionRequest
import com.kodraliu.localrock.shared.quick.QuickRoutine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The target of the launcher shortcuts. It hands the request to the app and stays, invisible, until
 * the result is shown: Android 13 drops the toast of an app that is off screen and may not post
 * notifications. A touch or Back closes it early; the command goes on. Not exported, so only the
 * app's own shortcuts can start it.
 */
class QuickActionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as LocalRockApp
        // A recreated activity (savedInstanceState != null) has already handed its request on.
        if (savedInstanceState == null) {
            quickActionRequestFrom(intent)?.let {
                app.runQuickAction(it)
                QuickActionService.start(this)
            }
        }
        if (app.quickActionsRunning.value == 0) return finish()
        lifecycleScope.launch {
            app.quickActionsRunning.first { it == 0 }
            finish()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        finish()
        return true
    }
}

internal fun quickActionRequestFrom(intent: Intent?): QuickActionRequest? =
    intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString?.let(QuickActionLink::parse)

internal fun quickActionIntent(context: Context, request: QuickActionRequest): Intent =
    Intent(Intent.ACTION_VIEW, QuickActionLink.build(request).toUri())
        .setClass(context, QuickActionActivity::class.java)

/** Launchers show about four shortcuts on a long-press; the three static ones come first. */
internal const val MAX_ROUTINE_SHORTCUTS = 4

/** One launcher shortcut per routine, for the robot the routines belong to. */
internal fun routineShortcuts(context: Context, routines: List<QuickRoutine>): List<ShortcutInfoCompat> {
    val limit = minOf(MAX_ROUTINE_SHORTCUTS, ShortcutManagerCompat.getMaxShortcutCountPerActivity(context) - 3)
    return routines.take(limit.coerceAtLeast(0)).mapIndexed { rank, routine ->
        ShortcutInfoCompat.Builder(context, "routine_${routine.duid}_${routine.sceneId}")
            .setShortLabel(routine.name.take(25))
            .setLongLabel(routine.name)
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_routine))
            .setIntent(quickActionIntent(context, QuickActionRequest(QuickAction.RunRoutine(routine.sceneId), routine.duid)))
            .setRank(rank)
            .build()
    }
}

/** Replaces the routine shortcuts with [routines]; an empty list removes them, as after signing out. */
internal fun publishRoutineShortcuts(context: Context, routines: List<QuickRoutine>) {
    if (!ShortcutManagerCompat.setDynamicShortcuts(context, routineShortcuts(context, routines))) {
        println("[VacLocal] routine shortcuts not published: rate limited")
    }
}
