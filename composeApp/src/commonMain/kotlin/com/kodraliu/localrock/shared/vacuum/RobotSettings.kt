package com.kodraliu.localrock.shared.vacuum

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlin.math.abs

const val CAMERA_BIT_ENABLED = 1 shl 0                 // 1: camera enabled
const val CAMERA_BIT_PET_MODE = 1 shl 1                // 2: "I have pets" / Pet mode (required for Find my pet)
const val CAMERA_BIT_PET_ALERT_SHOWN = 1 shl 7         // 128: pet mode alert acknowledged
const val CAMERA_BIT_OBSTACLE_PHOTOS = 1 shl 10        // 1024: save obstacle photos to map
const val CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY = 1 shl 11 // 2048: obstacle photo privacy consent
const val CAMERA_BIT_PET_SNAPSHOT = 1 shl 14           // 16384: save pet snapshots during cleans & Find my pet
private const val CAMERA_WRITABLE_MASK = (1 shl 15) - 1 // bit 15 is read-only

fun withPetModeEnabled(current: Int, enabled: Boolean): Int {
    var next = current and CAMERA_WRITABLE_MASK
    if (enabled) {
        next = next or CAMERA_BIT_PET_MODE or CAMERA_BIT_PET_ALERT_SHOWN
        if ((next and CAMERA_BIT_OBSTACLE_PHOTOS) != 0) {
            next = next or CAMERA_BIT_PET_SNAPSHOT
        }
    } else {
        next = next and CAMERA_BIT_PET_MODE.inv() and CAMERA_BIT_PET_SNAPSHOT.inv()
    }
    return next
}

fun withObstaclePhotosEnabled(current: Int, enabled: Boolean, grantPrivacyConsent: Boolean = false): Int {
    var next = current and CAMERA_WRITABLE_MASK
    if (enabled) {
        if (grantPrivacyConsent) {
            next = next or CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY
        }
        require((next and CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY) != 0) {
            "Obstacle photo privacy consent is required before enabling obstacle photos"
        }
        next = next or CAMERA_BIT_OBSTACLE_PHOTOS
    } else {
        next = next and CAMERA_BIT_OBSTACLE_PHOTOS.inv() and CAMERA_BIT_PET_SNAPSHOT.inv()
    }
    return next
}

fun withPetSnapshotEnabled(current: Int, enabled: Boolean): Int {
    var next = current and CAMERA_WRITABLE_MASK
    if (enabled) {
        if ((next and CAMERA_BIT_PET_MODE) != 0 && (next and CAMERA_BIT_OBSTACLE_PHOTOS) != 0) {
            next = next or CAMERA_BIT_PET_SNAPSHOT
        }
    } else {
        next = next and CAMERA_BIT_PET_SNAPSHOT.inv()
    }
    return next
}

data class RobotSettings(
    val volume: Int = 50,
    val childLock: Boolean = false,
    val ledEnabled: Boolean = true,
    val carpetMode: Int = 1, // set_carpet_clean_mode: 0 avoid, 1 rise (vacuum only), 2 vacuum and mop, 3 dynamic lift
    /** The robot has reported Dynamic lift while the app had it open, so it stays a choice after a change (#35). */
    val carpetDynamicLiftSeen: Boolean = false,
    /** Carpet modes the robot refused as a bad value (-10005), so the picker can say this robot doesn't take them (#35). */
    val carpetModesRefused: Set<Int> = emptySet(),
    /** Raw `get_camera_status` bitmask when the robot has an AI camera (null on non-camera models). */
    val cameraStatus: Int? = null,
) {
    val petModeEnabled: Boolean
        get() = cameraStatus != null && (cameraStatus and CAMERA_BIT_PET_MODE) != 0
    val obstaclePhotosEnabled: Boolean
        get() = cameraStatus != null && (cameraStatus and CAMERA_BIT_OBSTACLE_PHOTOS) != 0
    val obstaclePhotoPrivacyAgreed: Boolean
        get() = cameraStatus != null && (cameraStatus and CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY) != 0
    val petSnapsEnabled: Boolean
        get() = cameraStatus != null && (cameraStatus and CAMERA_BIT_PET_SNAPSHOT) != 0
}

/** The levels the volume picker offers, as change_sound_volume values (0-100). */
val VolumeLevels = listOf(0 to "Off", 30 to "Low", 60 to "Medium", 100 to "High")

/**
 * The picker level for a volume the robot reports. Only 0 is Off: a robot set to 10 elsewhere still
 * speaks, so it is Low, not the nearer Off.
 */
fun volumeLevelIndex(volume: Int): Int =
    if (volume <= 0) 0 else (1 until VolumeLevels.size).minBy { abs(VolumeLevels[it].first - volume) }

/** The level's name, with the robot's own value when it is between levels, e.g. "Low (10%)". */
fun volumeLabel(volume: Int): String {
    val (level, name) = VolumeLevels[volumeLevelIndex(volume)]
    return if (volume == level) name else "$name ($volume%)"
}

data class DockSettings(
    val washMode: Int? = null,
    val smartWash: SmartWashSettings? = null,
    val autoEmptyMode: Int? = null,
    val mopDrying: Boolean? = null,
    val dryTimeSeconds: Int? = null,
    val dryerAnswer: JsonObject? = null, // the whole answer, so a write can send back every field it held
    val washWaterTemperature: Int? = null,
)

data class SmartWashSettings(val mode: Int, val intervalSeconds: Int) {
    fun withFrequency(mode: Int, intervalMinutes: Int?): SmartWashSettings {
        require(mode in 0..2) { "Unsupported mop washing frequency" }
        require((mode == 0) == (intervalMinutes != null)) { "Choose an interval for time-based washing" }
        if (intervalMinutes != null) {
            require(intervalMinutes in 10..50 && intervalMinutes % 5 == 0) { "Invalid mop washing interval" }
        }
        return copy(mode = mode, intervalSeconds = intervalMinutes?.times(60) ?: intervalSeconds)
    }
}

internal fun parseSmartWashSettings(result: JsonElement?): SmartWashSettings? {
    val params = result as? JsonObject ?: return null
    val mode = (params["smart_wash"] as? JsonPrimitive)?.intOrNull ?: return null
    val interval = (params["wash_interval"] as? JsonPrimitive)?.intOrNull ?: return null
    return interval.takeIf { it > 0 }?.let { SmartWashSettings(mode, it) }
}

internal fun encodeSmartWashParams(settings: SmartWashSettings): JsonObject = JsonObject(mapOf(
    "smart_wash" to JsonPrimitive(settings.mode),
    "wash_interval" to JsonPrimitive(settings.intervalSeconds),
))

fun washFrequencyLabel(settings: SmartWashSettings?): String = when (settings?.mode) {
    null -> "Unavailable"
    0 -> if (settings.intervalSeconds % 60 == 0) "${settings.intervalSeconds / 60} min" else "${settings.intervalSeconds} sec"
    1 -> "By Room"
    2 -> "Smart Mop Wash"
    else -> "Unknown (${settings.mode})"
}

data class CleanSummary(
    val totalTimeSec: Long,
    val totalAreaMm2: Long,
    val totalCount: Int,
    val patrolCount: Int = 0,
)

data class DndSettings(
    val enabled: Boolean = false,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 8,
    val endMinute: Int = 0,
)

/**
 * The body for `app_set_dryer_setting`: the answer the robot gave with only `status`, and `on.dry_time`
 * when given, changed. The answer carries more than those two (cliff timings, a count, the heating
 * film time, the whole `off` block), and it is not known whether the robot merges a shorter body or
 * replaces what it holds, so everything it reported is sent back.
 */
internal fun dryerSettingBody(reported: JsonObject?, enabled: Boolean, dryTimeSeconds: Int?): JsonObject {
    val body = (reported ?: JsonObject(emptyMap())).toMutableMap()
    // On keeps a reported Scheduled (2) or Auto (1) start; only off, or no answer, picks the value.
    val held = (reported?.get("status") as? JsonPrimitive)?.intOrNull?.takeIf { it != 0 }
    body["status"] = JsonPrimitive(if (enabled) held ?: 1 else 0)
    if (dryTimeSeconds != null) {
        val on = ((reported?.get("on") as? JsonObject) ?: JsonObject(emptyMap())).toMutableMap()
        on["dry_time"] = JsonPrimitive(dryTimeSeconds)
        body["on"] = JsonObject(on)
    }
    return JsonObject(body)
}

/** The off-peak electricity window the robot is limited to, in the robot's local time. */
data class ValleySettings(
    val enabled: Boolean = false,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 6,
    val endMinute: Int = 0,
)

/**
 * A saved map. [savedAt] is when the robot last stored it and [backupAt] when its on-robot backup
 * was made, both in the robot's own epoch seconds; [backupAt] is null when the map has no backup.
 */
data class FloorMap(val name: String, val mapFlag: Int, val savedAt: Long? = null, val backupAt: Long? = null)

/**
 * Dynamic lift is a robot-side value some models report. The official app lists it only when it is the current mode;
 * LocalRock keeps listing it once the robot has reported it, so it can be chosen again after a change (#35).
 */
const val CARPET_MODE_DYNAMIC_LIFT = 3

/** `set_carpet_clean_mode` refuses a value this robot does not take with this code (Saros 20 Neo, #35). */
const val CARPET_MODE_REFUSED_CODE = -10005

/** Labels for `set_carpet_clean_mode` in value order (0 avoid, 1 rise, 2 vacuum and mop), as the official app names them. */
fun carpetModeOptions(current: Int, dynamicLiftSeen: Boolean = false): List<String> {
    val base = listOf("Avoid carpet", "Rise (vacuum only)", "Vacuum and mop (can wet carpet)")
    return if (current == CARPET_MODE_DYNAMIC_LIFT || dynamicLiftSeen) base + "Dynamic lift" else base
}

/** The carpet mode picker's choices, with a note on each mode the robot has refused. */
fun carpetModeChoices(settings: RobotSettings): List<FeatureChoice> =
    carpetModeOptions(settings.carpetMode, settings.carpetDynamicLiftSeen).mapIndexed { value, label ->
        FeatureChoice(value, label, if (value in settings.carpetModesRefused) "This robot doesn't accept this mode" else null)
    }
