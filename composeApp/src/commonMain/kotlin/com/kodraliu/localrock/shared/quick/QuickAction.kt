package com.kodraliu.localrock.shared.quick

import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.encodeURLParameter

/**
 * Something the user can ask for from outside the app: Siri, the Shortcuts app or a launcher
 * shortcut. Each one is a single command, run without opening the robot's screen.
 */
sealed interface QuickAction {
    /** Resume a paused job, or start a full clean, the way the main button does. */
    data object Start : QuickAction

    data object Pause : QuickAction

    data object Dock : QuickAction

    /** Clean these map segments, in this order. */
    data class CleanRooms(val segmentIds: List<Int>) : QuickAction {
        init {
            require(segmentIds.isNotEmpty()) { "No rooms to clean" }
        }
    }

    /** Run a routine saved on the server. */
    data class RunRoutine(val sceneId: Long) : QuickAction
}

/** An action and the robot it is for; with no [duid] the robot is picked as the app would open it. */
data class QuickActionRequest(
    val action: QuickAction,
    val duid: String? = null,
)

/**
 * The link form of a request, `localrock://quick?do=start&duid=…`. Android shortcuts carry it as
 * their intent data. It is only ever handed to the app's own non-exported activity, so no other
 * app can send one.
 */
object QuickActionLink {
    const val SCHEME = "localrock"
    const val HOST = "quick"
    private const val PREFIX = "$SCHEME://$HOST"

    /** More rooms than any map has; a link with more is not one this app made. */
    const val MAX_ROOMS = 64

    private const val KEY_DO = "do"
    private const val KEY_DUID = "duid"
    private const val KEY_ROOMS = "rooms"
    private const val KEY_ROUTINE = "routine"

    private const val DO_START = "start"
    private const val DO_PAUSE = "pause"
    private const val DO_DOCK = "dock"
    private const val DO_CLEAN_ROOMS = "clean_rooms"
    private const val DO_ROUTINE = "routine"

    fun build(request: QuickActionRequest): String {
        val params = buildList {
            when (val action = request.action) {
                QuickAction.Start -> add(KEY_DO to DO_START)
                QuickAction.Pause -> add(KEY_DO to DO_PAUSE)
                QuickAction.Dock -> add(KEY_DO to DO_DOCK)
                is QuickAction.CleanRooms -> {
                    add(KEY_DO to DO_CLEAN_ROOMS)
                    add(KEY_ROOMS to action.segmentIds.joinToString(","))
                }
                is QuickAction.RunRoutine -> {
                    add(KEY_DO to DO_ROUTINE)
                    add(KEY_ROUTINE to action.sceneId.toString())
                }
            }
            request.duid?.let { add(KEY_DUID to it) }
        }
        return PREFIX + "?" + params.joinToString("&") { (key, value) -> "$key=${value.encodeURLParameter()}" }
    }

    /** The request in [link], or null when it is not a well-formed quick-action link. */
    fun parse(link: String): QuickActionRequest? {
        if (!link.startsWith("$PREFIX?")) return null
        val params = parseQuery(link.substring(PREFIX.length + 1)) ?: return null
        val duid = params[KEY_DUID]?.also { if (it.isBlank()) return null }
        val action = when (params[KEY_DO]) {
            DO_START -> QuickAction.Start.takeIf { params.keys.only(KEY_DO, KEY_DUID) }
            DO_PAUSE -> QuickAction.Pause.takeIf { params.keys.only(KEY_DO, KEY_DUID) }
            DO_DOCK -> QuickAction.Dock.takeIf { params.keys.only(KEY_DO, KEY_DUID) }
            DO_CLEAN_ROOMS -> params[KEY_ROOMS]
                ?.takeIf { params.keys.only(KEY_DO, KEY_DUID, KEY_ROOMS) }
                ?.let(::parseRooms)
                ?.let { QuickAction.CleanRooms(it) }
            DO_ROUTINE -> params[KEY_ROUTINE]
                ?.takeIf { params.keys.only(KEY_DO, KEY_DUID, KEY_ROUTINE) }
                ?.toLongOrNull()
                ?.takeIf { it > 0 }
                ?.let { QuickAction.RunRoutine(it) }
            else -> null
        } ?: return null
        return QuickActionRequest(action, duid)
    }

    private fun Set<String>.only(vararg allowed: String): Boolean = all { it in allowed }

    /** Null when a key repeats or a pair has no `=`: a link this app made never does either. */
    private fun parseQuery(query: String): Map<String, String>? {
        if (query.isEmpty()) return null
        val out = mutableMapOf<String, String>()
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) return null
            val key = pair.substring(0, eq)
            val value = runCatching { pair.substring(eq + 1).decodeURLQueryComponent() }.getOrNull() ?: return null
            if (out.put(key, value) != null) return null
        }
        return out
    }

    private fun parseRooms(value: String): List<Int>? {
        val parts = value.split(',')
        if (parts.isEmpty() || parts.size > MAX_ROOMS) return null
        val ids = parts.map { part -> part.toIntOrNull()?.takeIf { it > 0 } ?: return null }
        return ids.takeIf { it.distinct().size == it.size }
    }
}
