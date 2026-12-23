package com.kodraliu.localrock.shared.vacuum

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

const val CAMERA_BIT_REACTIVE_AVOIDANCE = 1 shl 0
const val CAMERA_BIT_PET_MODE = 1 shl 1
const val CAMERA_BIT_OBSTACLE_PHOTOS = 1 shl 10
const val CAMERA_BIT_PET_SNAPSHOT = 1 shl 14
const val CAMERA_BIT_MECHANICAL_READONLY = 1 shl 15

/** Bit 50 (Pet Snapshot) and bit 52 (New AI Recognition) gate the pet snapshot toggle in the official plugin. */
private const val PET_SNAPSHOT_BIT = 50
private const val NEW_AI_RECOGNITION_BIT = 52

/**
 * Bitmask stored via `get_camera_status` / `set_camera_status` for Reactive AI Obstacle Avoidance,
 * Pet Mode, Obstacle Photos, and Pet Snapshot. Unknown bits (including read-only bit 15) are
 * preserved untouched on every update.
 */
data class CameraStatusSettings(val raw: Int) {
    val reactiveAvoidance: Boolean get() = (raw and CAMERA_BIT_REACTIVE_AVOIDANCE) != 0
    val petMode: Boolean get() = (raw and CAMERA_BIT_PET_MODE) != 0
    val obstaclePhotos: Boolean get() = (raw and CAMERA_BIT_OBSTACLE_PHOTOS) != 0
    val petSnapshot: Boolean get() = (raw and CAMERA_BIT_PET_SNAPSHOT) != 0

    fun withReactiveAvoidance(on: Boolean): CameraStatusSettings = copy(
        raw = if (on) {
            raw or CAMERA_BIT_REACTIVE_AVOIDANCE
        } else {
            raw and (CAMERA_BIT_REACTIVE_AVOIDANCE or CAMERA_BIT_OBSTACLE_PHOTOS or CAMERA_BIT_PET_SNAPSHOT).inv()
        },
    )

    fun withPetMode(on: Boolean): CameraStatusSettings = copy(
        raw = if (on) {
            raw or CAMERA_BIT_PET_MODE
        } else {
            raw and (CAMERA_BIT_PET_MODE or CAMERA_BIT_PET_SNAPSHOT).inv()
        },
    )

    fun withObstaclePhotos(on: Boolean): CameraStatusSettings = copy(
        raw = if (on) {
            raw or CAMERA_BIT_REACTIVE_AVOIDANCE or CAMERA_BIT_OBSTACLE_PHOTOS
        } else {
            raw and (CAMERA_BIT_OBSTACLE_PHOTOS or CAMERA_BIT_PET_SNAPSHOT).inv()
        },
    )

    fun withPetSnapshot(on: Boolean): CameraStatusSettings = copy(
        raw = if (on) {
            raw or CAMERA_BIT_REACTIVE_AVOIDANCE or CAMERA_BIT_PET_MODE or
                CAMERA_BIT_OBSTACLE_PHOTOS or CAMERA_BIT_PET_SNAPSHOT
        } else {
            raw and CAMERA_BIT_PET_SNAPSHOT.inv()
        },
    )
}

/** Parses a `get_camera_status` response (`[int]` or `int`). Negative or non-numeric answers return null. */
fun parseCameraStatus(result: JsonElement?): CameraStatusSettings? {
    val prim = when (result) {
        is JsonArray -> result.firstOrNull() as? JsonPrimitive
        is JsonPrimitive -> result
        else -> null
    } ?: return null
    val value = prim.intOrNull?.takeIf { it >= 0 } ?: return null
    return CameraStatusSettings(value)
}

fun isPetSnapshotSupported(newFeatureSet: String?): Boolean =
    newFeatureBit(newFeatureSet, PET_SNAPSHOT_BIT) && newFeatureBit(newFeatureSet, NEW_AI_RECOGNITION_BIT)
