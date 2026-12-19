package com.kodraliu.localrock

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import com.kodraliu.localrock.shared.quick.QuickAction
import com.kodraliu.localrock.shared.quick.QuickActionLink
import com.kodraliu.localrock.shared.quick.QuickActionRequest
import com.kodraliu.localrock.shared.quick.QuickRoutine

/**
 * The target of the launcher shortcuts. It shows nothing: it hands the request to the app, which
 * runs it and reports with a toast, and closes at once so the launcher stays in front. Not
 * exported, so only the app's own shortcuts can start it.
 */
class QuickActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A recreated activity (savedInstanceState != null) has already handed its request on.
        if (savedInstanceState == null) quickActionRequestFrom(intent)?.let { (application as LocalRockApp).runQuickAction(it) }
        finish()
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
