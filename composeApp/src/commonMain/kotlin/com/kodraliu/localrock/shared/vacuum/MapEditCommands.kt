package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.protocol.V1Response
import com.kodraliu.localrock.shared.vacuum.map.DOOR_SILL_TYPE_DELETED_HIGH
import com.kodraliu.localrock.shared.vacuum.map.DOOR_SILL_TYPE_REAL
import com.kodraliu.localrock.shared.vacuum.map.DOOR_SILL_TYPE_SMART
import com.kodraliu.localrock.shared.vacuum.map.DoorSillMeta
import com.kodraliu.localrock.shared.vacuum.map.MapObstacle
import com.kodraliu.localrock.shared.vacuum.map.MapZone
import com.kodraliu.localrock.shared.vacuum.map.NEW_RECT_CARPET_FLAGS
import com.kodraliu.localrock.shared.vacuum.map.ParsedMap
import com.kodraliu.localrock.shared.vacuum.map.VirtualWall
import com.kodraliu.localrock.shared.vacuum.map.ZoneKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.jsonPrimitive

/*
 * Map editing commands (legacy V1 robots).
 *
 * Every payload below is copied from a capture of the official Roborock app editing an S8 Pro
 * Ultra through local_roborock_server (decompiled_mqtt.jsonl, 2026-09-28). The capture overrides
 * what older firmware used: on this firmware the
 * commands take a `{"data": ...}` object, several add `"need_retry": 1` (answered first with
 * `["retry"]`, then with the real result), and the app brackets edits with start_edit_map /
 * end_edit_map. All coordinates are robot millimetres, the same space the map blocks use.
 *
 * Older firmware takes the same commands without the `{"data": ...}` object; [sendDataCommand]
 * falls back to that.
 *
 * Deliberately missing until a capture shows it: no-mop zones.
 */

/** The robot answered a command with an error object. */
class RobotCommandException(val method: String, val error: JsonObject) :
    RuntimeException(robotErrorText(method, error))

private fun robotErrorText(method: String, error: JsonObject): String {
    val message = runCatching { error["message"]?.jsonPrimitive?.contentOrNull }.getOrNull()
    val code = runCatching { error["code"]?.jsonPrimitive?.contentOrNull }.getOrNull()
    return "The robot refused $method" + (message?.let { ": $it" } ?: "") + (code?.let { " (code $it)" } ?: "")
}

/** Invalid edit caught before anything is sent to the robot. */
class MapEditException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

fun V1Response.requireOk(method: String): V1Response {
    error?.let { throw RobotCommandException(method, it) }
    return this
}

/**
 * What firmware puts in `result`, with no error object, for a method it has no handler for. An S7
 * on 02.16.12 answered set_carpet_area and app_set_smart_door_sill this way: `"result":
 * "unknown_method"`.
 */
internal const val UNKNOWN_METHOD_RESULT = "unknown_method"

/** The robot doesn't know [method] at all, so nothing was changed. */
class RobotUnsupportedCommandException(val method: String) :
    RuntimeException("The robot doesn't support $method")

/** True when the answer is `"unknown_method"`, bare or as the only item of a list. */
internal fun V1Response.isUnknownMethod(): Boolean {
    val r = result
    val value = (if (r is JsonArray && r.size == 1) r[0] else r) as? JsonPrimitive ?: return false
    return value.isString && value.content == UNKNOWN_METHOD_RESULT
}

/**
 * [requireOk], and also fails when the robot doesn't know the command. That answer carries no
 * error object, so [requireOk] alone takes it as success.
 */
fun V1Response.requireApplied(method: String): V1Response {
    requireOk(method)
    if (isUnknownMethod()) throw RobotUnsupportedCommandException(method)
    return this
}

/** Thrown after a save the robot took only in part: it doesn't support [refused]. */
class UnsupportedMapEditException(val refused: Set<ZoneKind>, savedOther: Boolean) :
    RuntimeException(unsupportedMapEditMessage(refused, savedOther))

private fun unsupportedKindsText(kinds: Set<ZoneKind>): String = listOfNotNull(
    "carpet areas".takeIf { ZoneKind.CARPET in kinds },
    "ignore-carpet zones".takeIf { ZoneKind.IGNORE_CARPET in kinds },
    "thresholds".takeIf { ZoneKind.THRESHOLD in kinds },
    "cliff zones".takeIf { ZoneKind.CLIFF in kinds },
).joinToString(" or ")

/** What to tell the user after a save in which the robot refused [refused]. */
internal fun unsupportedMapEditMessage(refused: Set<ZoneKind>, savedOther: Boolean): String =
    "This robot doesn't support ${unsupportedKindsText(refused)}, so they were not saved." +
        if (savedOther) " Your other changes were saved." else ""

/** Note for the editor when the robot doesn't support some kinds, or null. */
fun unsupportedMapEditNote(unsupported: Set<ZoneKind>): String? =
    unsupportedKindsText(unsupported).takeIf { it.isNotEmpty() }?.let { "This robot doesn't support $it." }

/** `new_feature_info` bit for drawing carpet areas (python-roborock is_map_carpet_add_support). */
private const val MAP_CARPET_ADD_MASK = 1L shl 30

/**
 * Masks over the last 8 characters of `new_feature_info_str` for thresholds (python-roborock
 * is_support_custom_door_sill and is_support_smart_door_sill).
 */
private const val CUSTOM_DOOR_SILL_MASK = 32L
private const val SMART_DOOR_SILL_MASK = 1024L

/**
 * Kinds the robot's own `app_get_init_status` flags say it can't store, so the editor can grey their
 * tools out before anything is drawn. An S7 on 02.16.12 reports neither carpet areas nor thresholds,
 * and answers both commands with unknown_method. An unknown flag blocks nothing, and neither does a
 * kind the map already holds: the robot plainly stores those.
 */
fun advertisedUnsupportedMapEdits(
    newFeatureInfo: Long?,
    newFeatureInfoStr: String?,
    mapHasCarpets: Boolean,
    mapHasThresholds: Boolean,
    mapHasIgnoreCarpets: Boolean = false,
): Set<ZoneKind> = buildSet {
    if (newFeatureInfo != null && (newFeatureInfo and MAP_CARPET_ADD_MASK) == 0L && !mapHasCarpets) {
        add(ZoneKind.CARPET)
    }
    val low = newFeatureInfoStr?.takeIf { it.length >= 8 }?.takeLast(8)?.toLongOrNull(16)
    if (low != null && (low and (CUSTOM_DOOR_SILL_MASK or SMART_DOOR_SILL_MASK)) == 0L && !mapHasThresholds) {
        add(ZoneKind.THRESHOLD)
    }
}

/**
 * Sends the changed categories of a zones-and-walls save in order. [restrictions] failing fails the
 * save. A robot that doesn't know the [carpets] or [thresholds] command leaves that category out
 * and the rest is still sent. Returns the kinds the robot refused that way.
 */
internal suspend fun sendMapEditCategories(
    restrictions: (suspend () -> Any?)?,
    carpets: (suspend () -> Any?)?,
    thresholds: (suspend () -> Any?)?,
    cliffs: (suspend () -> Any?)? = null,
    ignoreCarpets: (suspend () -> Any?)? = null,
): Set<ZoneKind> {
    val refused = mutableSetOf<ZoneKind>()
    restrictions?.invoke()
    for ((kind, send) in listOf(
        ZoneKind.CARPET to carpets,
        ZoneKind.IGNORE_CARPET to ignoreCarpets,
        ZoneKind.THRESHOLD to thresholds,
        ZoneKind.CLIFF to cliffs,
    )) {
        if (send == null) continue
        try {
            send()
        } catch (e: RobotUnsupportedCommandException) {
            refused += kind
        }
    }
    return refused
}

/** Largest coordinate the robot's map can hold: 1024 pixels of 50 mm. */
internal const val MAX_MAP_COORD_MM = 51_200

/** `save_map` vertex cap kept for legacy restriction UI counters (walls count 2, zones 4). */
internal const val MAX_RESTRICTION_VERTICES = 68

/** Official per-type and total restriction limits for `save_map`. */
internal const val MAX_RESTRICTIONS_PER_TYPE = 10
internal const val MAX_RESTRICTIONS_TOTAL = 30
internal const val MAX_THRESHOLDS = 15
internal const val MAX_CLIFF_ZONES = 10
internal const val MAX_IGNORE_CARPET_ZONES = 10
internal const val MAX_IGNORED_OBSTACLES = 50

internal const val SAVE_MAP_TYPE_NO_GO = 0
internal const val SAVE_MAP_TYPE_WALL = 1
internal const val SAVE_MAP_TYPE_NO_MOP = 2
internal const val SAVE_MAP_TYPE_MOP_ONLY = 3

/**
 * Trailing entry the official app always appends to save_map, `[100, mapFlag]` of the map being
 * edited: captured as `[100, 0]` on a robot whose only map had mapFlag 0, and `[100, 1]` worked on a
 * Qrevo S Pro whose only map is map 1 (issue #88).
 */
internal const val SAVE_MAP_TYPE_MAP_INDEX = 100

/**
 * The map index map edits need. With one saved map it is that map (the captured case). With several, it is
 * the map the robot reports as loaded ([loadedMapFlag], from map_status), since the live map the editor
 * shows is always the loaded one (#113). Null when that can't be told: no saved map, or several and the
 * robot names none of them as loaded.
 */
fun saveMapIndex(floorMaps: List<FloorMap>, loadedMapFlag: Int? = null): Int? =
    floorMaps.singleOrNull()?.mapFlag
        ?: loadedMapFlag?.takeIf { flag -> floorMaps.any { it.mapFlag == flag } }

/**
 * Reasons [map]'s restrictions can't be saved safely, or null when they can. save_map replaces
 * the robot's whole set, so anything on the map this app can't write back must block it.
 * Thresholds and carpets are unaffected: the official app's save_map never carries them, they
 * have their own commands.
 */
fun restrictionSaveBlocker(map: ParsedMap, mapIndex: Int?): String? = mapIndexBlocker(mapIndex) ?: when {
    map.unmodeledRestrictionBlocks.isNotEmpty() ->
        "This map has unmodeled restriction zones. LocalRock can't write them back yet, so saving here could delete them."
    else -> null
}

/** Per-type (10) and total (30) restriction cap check for `save_map`. */
fun restrictionLimitBlocker(walls: Int, noGo: Int, noMop: Int = 0, mopOnly: Int = 0): String? {
    val total = walls + noGo + noMop + mopOnly
    return when {
        walls > MAX_RESTRICTIONS_PER_TYPE -> "Too many invisible walls: at most $MAX_RESTRICTIONS_PER_TYPE allowed"
        noGo > MAX_RESTRICTIONS_PER_TYPE -> "Too many no-go zones: at most $MAX_RESTRICTIONS_PER_TYPE allowed"
        noMop > MAX_RESTRICTIONS_PER_TYPE -> "Too many no-mop zones: at most $MAX_RESTRICTIONS_PER_TYPE allowed"
        mopOnly > MAX_RESTRICTIONS_PER_TYPE -> "Too many mop-only areas: at most $MAX_RESTRICTIONS_PER_TYPE allowed"
        total > MAX_RESTRICTIONS_TOTAL -> "Too many restrictions: $total of $MAX_RESTRICTIONS_TOTAL allowed"
        else -> null
    }
}

/**
 * Map edits name the map they change by its mapFlag (save_map's `[100, n]`, and `"map_index": n` on
 * carpets and thresholds). That map need not be map 0: a robot that once had a second floor can keep its
 * only map as map 1. With several maps it is the loaded one, so edits are blocked until the robot says
 * which map that is.
 */
fun mapIndexBlocker(mapIndex: Int?): String? =
    if (mapIndex == null) "LocalRock can't tell which saved map the robot has loaded, so map edits can't be saved. Load a map under Maps and try again." else null

/**
 * Set when the robot has loaded another map since the editor started on [editedMapIndex]: the edits on
 * screen belong to that map, and saving them under [mapIndex] would overwrite another floor (#113).
 */
fun mapSwitchedBlocker(editedMapIndex: Int?, mapIndex: Int?): String? =
    if (editedMapIndex != null && mapIndex != editedMapIndex) MAP_SWITCHED_MESSAGE else null

internal const val MAP_SWITCHED_MESSAGE =
    "The robot loaded another map while you were editing, so these changes can't be saved. Reopen the editor and try again."

internal const val MAP_LOADING_MESSAGE =
    "The robot is still loading this map after the switch. Map editing opens again in about a minute."

fun restrictionVertexCount(walls: Int, zones: Int): Int = walls * 2 + zones * 4

private fun coord(v: Int): JsonPrimitive {
    if (v !in 0..MAX_MAP_COORD_MM) throw MapEditException("Coordinate $v mm is outside the map")
    return JsonPrimitive(v)
}

private fun quad(z: MapZone): List<JsonPrimitive> =
    listOf(coord(z.x0), coord(z.y0), coord(z.x1), coord(z.y1), coord(z.x2), coord(z.y2), coord(z.x3), coord(z.y3))

private fun withRetry(data: JsonElement) = JsonObject(mapOf("data" to data, "need_retry" to JsonPrimitive(1)))

/** The robot's answer to params in a shape it does not take (S7: "Param is not an array"). */
internal const val PARAM_FORMAT_REFUSED_CODE = -10005

/** Firmware that knows the wrapped form acknowledged it with `["retry"]` within a second (captured). */
private const val RETRY_ACK_TIMEOUT_MS = 6_000L

/** Which params shape a robot takes for the commands sent through [sendDataCommand]. */
internal class DataParamsFormat {
    /** True once the robot has taken a command as plain params. */
    var plain = false
}

internal fun V1Response.errorCode(): Int? =
    runCatching { error?.get("code")?.jsonPrimitive?.contentOrNull?.toIntOrNull() }.getOrNull()

/**
 * Send a command whose captured params are `{"data": <data>, "need_retry": 1}`. Older firmware
 * takes [data] alone as the params:
 * - an S7 on 02.15.78 refused the wrapped save_map with -10005 "Param is not an array" and applied
 *   the plain save_map, split_segment and merge_segment (tested on the robot by the reporter of
 *   issue #14);
 * - an S5 Max never answered the wrapped load_multi_map (issue #11).
 *
 * So the wrapped form goes first, and the plain one follows when the robot refuses the shape or
 * stays silent: [send] throws [RobotSilentException] when not even the `["retry"]` arrives. A
 * refused or ignored command changed nothing, so sending it again is safe. Once the plain form
 * has been taken, [format] keeps the robot on it.
 */
internal suspend fun sendDataCommand(
    format: DataParamsFormat,
    data: JsonElement,
    send: suspend (params: JsonElement, wrapped: Boolean) -> V1Response,
): V1Response {
    if (!format.plain) {
        val answer = try {
            send(withRetry(data), true)
        } catch (e: RobotSilentException) {
            null
        }
        if (answer != null && answer.errorCode() != PARAM_FORMAT_REFUSED_CODE) return answer
    }
    val answer = send(data, false)
    if (answer.errorCode() != PARAM_FORMAT_REFUSED_CODE) format.plain = true
    return answer
}

internal suspend fun VacuumSession.sendData(method: String, data: JsonElement): V1Response =
    sendDataCommand(dataParamsFormat, data) { params, wrapped ->
        sendCommandRaw(
            method, params,
            timeoutMs = MAP_EDIT_TIMEOUT_MS,
            firstReplyTimeoutMs = if (wrapped) RETRY_ACK_TIMEOUT_MS else null,
        )
    }.requireOk(method)

/**
 * `{"data": [walls..., no-go..., no-mop..., mop-only..., [100, mapIndex]], "need_retry": 1}`,
 * matching the official app's `save_map` payload. Zone corners round-trip in their original order.
 */
internal fun encodeSaveMapParams(
    noGoZones: List<MapZone>,
    walls: List<VirtualWall>,
    mapIndex: Int,
    noMopZones: List<MapZone> = emptyList(),
    mopOnlyZones: List<MapZone> = emptyList(),
): JsonObject = withRetry(saveMapData(noGoZones, walls, mapIndex, noMopZones, mopOnlyZones))

/**
 * `[walls..., no-go..., no-mop..., mop-only..., [100, mapIndex]]`. Enforces the official 10 per-type
 * and 30 total restriction caps.
 */
internal fun saveMapData(
    noGoZones: List<MapZone>,
    walls: List<VirtualWall>,
    mapIndex: Int,
    noMopZones: List<MapZone> = emptyList(),
    mopOnlyZones: List<MapZone> = emptyList(),
): JsonArray {
    restrictionLimitBlocker(walls.size, noGoZones.size, noMopZones.size, mopOnlyZones.size)?.let {
        throw MapEditException(it)
    }
    val entries = buildList {
        walls.forEach { w ->
            add(JsonArray(listOf(JsonPrimitive(SAVE_MAP_TYPE_WALL), coord(w.x0), coord(w.y0), coord(w.x1), coord(w.y1))))
        }
        noGoZones.forEach { add(JsonArray(listOf(JsonPrimitive(SAVE_MAP_TYPE_NO_GO)) + quad(it))) }
        noMopZones.forEach { add(JsonArray(listOf(JsonPrimitive(SAVE_MAP_TYPE_NO_MOP)) + quad(it))) }
        mopOnlyZones.forEach { add(JsonArray(listOf(JsonPrimitive(SAVE_MAP_TYPE_MOP_ONLY)) + quad(it))) }
        add(JsonArray(listOf(JsonPrimitive(SAVE_MAP_TYPE_MAP_INDEX), JsonPrimitive(mapIndex))))
    }
    return JsonArray(entries)
}

/** `{"data": [segment, xA, yA, xB, yB], "need_retry": 1}` */
internal fun encodeSplitSegmentParams(segment: Int, xA: Int, yA: Int, xB: Int, yB: Int): JsonObject =
    withRetry(splitSegmentData(segment, xA, yA, xB, yB))

internal fun splitSegmentData(segment: Int, xA: Int, yA: Int, xB: Int, yB: Int): JsonArray =
    JsonArray(listOf(JsonPrimitive(segment), coord(xA), coord(yA), coord(xB), coord(yB)))

/** Direction value the official app sends for materials that have none. */
internal const val NO_DIRECTION = -1
internal const val FLOOR_DIRECTION_FEATURE_BIT = 11

/**
 * `{"data": [[segment, material, direction]]}` on robots that advertise floor-direction support
 * (low32 bit 11 / 2048), or `{"data": [[segment, material]]}` when floor direction is unsupported.
 */
internal fun encodeGroundMaterialParams(
    segment: Int,
    materialId: Int,
    direction: Int?,
    includeDirection: Boolean = true,
): JsonObject {
    val tuple = if (includeDirection) {
        listOf(JsonPrimitive(segment), JsonPrimitive(materialId), JsonPrimitive(direction ?: NO_DIRECTION))
    } else {
        listOf(JsonPrimitive(segment), JsonPrimitive(materialId))
    }
    return JsonObject(mapOf("data" to JsonArray(listOf(JsonArray(tuple)))))
}

/**
 * One row of the robot's segment table, as `get_room_mapping` returns it. [tagId] is null on
 * firmware that lists no tag column.
 */
data class SegmentEntry(val segment: Int, val roomId: String, val tagId: Int?)

/**
 * Tag for a segment the robot lists without one: a segment that gets its first table entry, or
 * any row on firmware without a tag column. In the capture the official app gave the previously
 * unlisted segment 24 tag 12 when the user named it.
 */
internal const val NEW_SEGMENT_TAG = 12

/**
 * The robot's `get_room_mapping` answer as `[segment, roomId, tag]` rows, or `[segment, roomId]`
 * rows on firmware without tags (S7 on 02.16.12, S4 on 02.06.26). An empty list means no room has
 * been assigned yet (S7 Max Ultra, Qrevo Edge, #33). Null means the answer is not a table this app
 * can write back whole, so name_segment must not be sent. A table that mixes the two row shapes is
 * one of those.
 */
internal fun parseSegmentTable(result: JsonElement?): List<SegmentEntry>? {
    val rows = result as? JsonArray ?: return null
    val tagged = (rows.firstOrNull() as? JsonArray)?.let { it.size >= 3 }
    return rows.map { row ->
        if (row !is JsonArray || row.size < 2 || (row.size >= 3) != tagged) return null
        val segment = (row[0] as? JsonPrimitive)?.intOrNull ?: return null
        val roomId = (row[1] as? JsonPrimitive)?.content ?: return null
        val tag = if (row.size >= 3) (row[2] as? JsonPrimitive)?.intOrNull ?: return null else null
        SegmentEntry(segment, roomId, tag)
    }
}

/**
 * `{"data": [{"iotRoomId", "robotRoomId", "robotTagId"}, ...], "need_retry": 1}` with the whole
 * table, sorted by segment like the official app sent it.
 */
internal fun encodeNameSegmentParams(table: List<SegmentEntry>): JsonObject = withRetry(nameSegmentData(table))

internal fun nameSegmentData(table: List<SegmentEntry>): JsonArray =
    JsonArray(table.sortedBy { it.segment }.map { e ->
        JsonObject(mapOf(
            "iotRoomId" to JsonPrimitive(e.roomId),
            "robotRoomId" to JsonPrimitive(e.segment),
            // Firmware without a tag column took 12 on a named segment (S7, 2026-11-15) and still
            // lists no tag afterwards, so an untagged row is written back with it.
            "robotTagId" to JsonPrimitive(e.tagId ?: NEW_SEGMENT_TAG),
        ))
    })

/**
 * The final name_segment answer maps each segment to its id afterwards:
 * `[{"oldId": 16, "newId": 16}, ...]`. Returns old -> new; empty if the shape is unexpected.
 */
internal fun parseSegmentRenumbering(result: JsonElement?): Map<Int, Int> {
    val list = result as? JsonArray ?: return emptyMap()
    return list.mapNotNull { e ->
        val o = e as? JsonObject ?: return@mapNotNull null
        val old = o["oldId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
        val new = o["newId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
        old to new
    }.toMap()
}

suspend fun VacuumSession.startEditMap(): V1Response = sendCommand("start_edit_map").requireOk("start_edit_map")
suspend fun VacuumSession.endEditMap(): V1Response = sendCommand("end_edit_map").requireOk("end_edit_map")

/**
 * Run [block] between start_edit_map and end_edit_map, as the official app does around
 * save_map and floor type changes. end_edit_map is sent even when [block] fails.
 */
suspend fun <T> VacuumSession.inEditSession(block: suspend () -> T): T {
    startEditMap()
    try {
        return block()
    } finally {
        runCatching { endEditMap() }
    }
}

/** Replaces the robot's whole restriction set with these walls, no-go, no-mop, and mop-only zones. */
suspend fun VacuumSession.saveMap(
    noGoZones: List<MapZone>,
    walls: List<VirtualWall>,
    mapIndex: Int,
    noMopZones: List<MapZone> = emptyList(),
    mopOnlyZones: List<MapZone> = emptyList(),
): V1Response = sendData("save_map", saveMapData(noGoZones, walls, mapIndex, noMopZones, mopOnlyZones))

/**
 * `{"map_index": 0, "type": 1, "zone_data": [[8 coords], ...]}`. The list is the complete set of
 * carpet areas: adding one re-sent the existing one, deleting one sent the rest (captured).
 *
 * When [withFlags] is true (Block 39 present or `CarpetCustomClean` bit 49 supported), includes
 * `"flags": [...]` in `zone_data` order, preserving existing carpet flags and assigning
 * [defaultNewFlags] (`0` on Custom Carpet Clean robots without shape support, else `0x02338000`) to new carpets.
 */
internal fun encodeCarpetAreaParams(
    carpets: List<MapZone>,
    mapIndex: Int,
    withFlags: Boolean,
    defaultNewFlags: Long = NEW_RECT_CARPET_FLAGS,
): JsonObject {
    mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
    return JsonObject(buildMap {
        if (withFlags) put("flags", JsonArray(carpets.map { JsonPrimitive(it.flags ?: defaultNewFlags) }))
        put("map_index", JsonPrimitive(mapIndex))
        put("type", JsonPrimitive(CARPET_AREA_TYPE))
        put("zone_data", JsonArray(carpets.map { JsonArray(quad(it)) }))
    })
}

/** The only carpet area type the official app sent. */
internal const val CARPET_AREA_TYPE = 1

internal fun supportsSmartDoorSill(newFeatureInfoStr: String?): Boolean = newFeatureBit(newFeatureInfoStr, 10)

internal fun supportsCustomDoorSillOnly(newFeatureInfoStr: String?): Boolean =
    newFeatureBit(newFeatureInfoStr, 5) && !newFeatureBit(newFeatureInfoStr, 10)

/**
 * Lossless `app_set_smart_door_sill` payload preserving Block 31 (`sillType = 1` SmartSill),
 * Block 28 + 49 (`sillType = 2` RealSill with `sides_infos`, `attrs`, `side_heights`), and
 * deleted high sills (`sillType = 3`, emitted only in `zones`).
 *
 * `sides_infos`, `attrs`, and `side_heights` are emitted strictly for `sillType == 2` entries.
 */
internal fun encodeThresholdParams(
    thresholds: List<MapZone>,
    mapIndex: Int,
    originalThresholds: List<MapZone> = emptyList(),
): JsonObject {
    mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
    val realEntries = thresholds.filter { (it.sillMeta?.sillType ?: DOOR_SILL_TYPE_REAL) == DOOR_SILL_TYPE_REAL }
    if (realEntries.size > MAX_THRESHOLDS) {
        throw MapEditException("Too many thresholds: at most $MAX_THRESHOLDS allowed")
    }
    val deletedHighSills = originalThresholds.filter { orig ->
        val meta = orig.sillMeta
        meta != null && meta.fromRobot && meta.isHighSill && !thresholds.any { cur ->
            if (meta.originIndex != null && cur.sillMeta?.originIndex != null) {
                cur.sillMeta.originIndex == meta.originIndex
            } else {
                zoneMatches(orig, cur)
            }
        }
    }
    val zoneEntries = buildList {
        thresholds.forEach { z ->
            val sillType = z.sillMeta?.sillType ?: DOOR_SILL_TYPE_REAL
            add(JsonArray(listOf(JsonPrimitive(sillType)) + quad(z)))
        }
        deletedHighSills.forEach { orig ->
            add(JsonArray(listOf(JsonPrimitive(DOOR_SILL_TYPE_DELETED_HIGH)) + quad(orig)))
        }
    }
    return JsonObject(mapOf(
        "attrs" to JsonArray(realEntries.map { JsonPrimitive(it.sillMeta?.attrs ?: 0) }),
        "map_index" to JsonPrimitive(mapIndex),
        "side_heights" to JsonArray(realEntries.map { z ->
            val heights = z.sillMeta?.sideHeights?.takeIf { it.size == 4 } ?: listOf(0, 0, 0, 0)
            JsonArray(heights.map(::JsonPrimitive))
        }),
        "sides_infos" to JsonArray(realEntries.map { z ->
            val sides = z.sillMeta?.sides?.takeIf { it.size == 4 } ?: listOf(0, 0, 0, 0)
            JsonArray(sides.map(::JsonPrimitive))
        }),
        "zones" to JsonArray(zoneEntries),
    ))
}

/** Legacy `app_set_door_sill_blocks` payload for robots advertising `CustomDoorSill` (bit 5) without `SmartDoorSill` (bit 10). */
internal fun encodeDoorSillBlocksParams(thresholds: List<MapZone>, mapIndex: Int): JsonObject {
    mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
    val realEntries = thresholds.filter { (it.sillMeta?.sillType ?: DOOR_SILL_TYPE_REAL) != DOOR_SILL_TYPE_SMART }
    if (realEntries.size > MAX_THRESHOLDS) {
        throw MapEditException("Too many thresholds: at most $MAX_THRESHOLDS allowed")
    }
    return JsonObject(mapOf(
        "map_index" to JsonPrimitive(mapIndex),
        "zone_data" to JsonArray(realEntries.map { JsonArray(quad(it)) }),
    ))
}

internal const val THRESHOLD_TYPE = DOOR_SILL_TYPE_REAL
internal const val CLIFF_ZONE_TYPE = 1

/** `app_set_smart_cliff_forbidden` payload: `{"map_index": id, "zones": [[1, x0..y3], ...]}` (cap 10). */
internal fun encodeCliffForbiddenParams(cliffZones: List<MapZone>, mapIndex: Int): JsonObject {
    mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
    if (cliffZones.size > MAX_CLIFF_ZONES) {
        throw MapEditException("Too many cliff zones: at most $MAX_CLIFF_ZONES allowed")
    }
    return JsonObject(mapOf(
        "map_index" to JsonPrimitive(mapIndex),
        "zones" to JsonArray(cliffZones.map { JsonArray(listOf(JsonPrimitive(CLIFF_ZONE_TYPE)) + quad(it)) }),
    ))
}

/** Width of the threshold strips the official app drew (both captured ones measured ~114 mm). */
internal const val THRESHOLD_WIDTH_MM = 114

/**
 * A threshold strip along the line A-B, [THRESHOLD_WIDTH_MM] wide, with corners in the order the
 * official app used: A and B on one side, then B and A on the other. Preserves [baseMeta] for an
 * edited [DOOR_SILL_TYPE_REAL] sill and promotes a reshaped [DOOR_SILL_TYPE_SMART] sill to real.
 */
fun thresholdStrip(a: Pair<Int, Int>, b: Pair<Int, Int>, baseMeta: DoorSillMeta? = null): MapZone {
    val dx = (b.first - a.first).toDouble()
    val dy = (b.second - a.second).toDouble()
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    if (len == 0.0) throw MapEditException("Draw the threshold as a line across the doorway")
    val half = THRESHOLD_WIDTH_MM / 2.0
    val nx = -dy / len * half
    val ny = dx / len * half
    fun p(x: Int, y: Int, sign: Int) =
        kotlin.math.round(x + sign * nx).toInt() to kotlin.math.round(y + sign * ny).toInt()
    val a1 = p(a.first, a.second, 1); val b1 = p(b.first, b.second, 1)
    val b2 = p(b.first, b.second, -1); val a2 = p(a.first, a.second, -1)
    val meta = when {
        baseMeta != null && baseMeta.sillType == DOOR_SILL_TYPE_REAL -> baseMeta
        else -> DoorSillMeta(sillType = DOOR_SILL_TYPE_REAL)
    }
    return MapZone(
        a1.first, a1.second, b1.first, b1.second, b2.first, b2.second, a2.first, a2.second,
        ZoneKind.THRESHOLD,
        sillMeta = meta,
    )
}

/** `{"data": [segmentA, segmentB], "need_retry": 1}` */
internal fun encodeMergeSegmentParams(segmentA: Int, segmentB: Int): JsonObject =
    withRetry(mergeSegmentData(segmentA, segmentB))

internal fun mergeSegmentData(segmentA: Int, segmentB: Int): JsonArray =
    JsonArray(listOf(JsonPrimitive(segmentA), JsonPrimitive(segmentB)))

/** The robot's answer when it can't divide a room along the given line. */
internal const val SPLIT_FAILED_CODE = -10006

/**
 * What the robot's `-10006 Split map failed` means in practice. It checks that the line cuts the
 * room in two, not how long the line is: on a Qrevo Pro a 1100 long cut across a narrow room worked
 * while a 950 long cut that stopped inside a wider room did not, and the official app was refused
 * the same way for a line that ended inside the room. A 5400 long line past both walls worked.
 */
internal const val SPLIT_REFUSED_MESSAGE =
    "The robot couldn't split the room along that line. Draw the line all the way across the room, " +
        "past the wall on both sides, so it cuts the room in two."

/** A refused split in words that say what to change; any other error is left as it was. */
internal fun splitFailure(e: RobotCommandException): Exception =
    if (e.code() == SPLIT_FAILED_CODE) MapEditException(SPLIT_REFUSED_MESSAGE) else e

/**
 * The two ways to send a split line, in the order to try them. In the capture the robot refused a
 * line (`-10006 Split map failed`) and accepted the same line with its ends swapped; the accepted
 * one started at the lower Y. So the lower-Y end goes first, and the reverse is the fallback.
 */
internal fun splitLineAttempts(a: Pair<Int, Int>, b: Pair<Int, Int>): List<Pair<Pair<Int, Int>, Pair<Int, Int>>> {
    val aFirst = a.second < b.second || (a.second == b.second && a.first <= b.first)
    val first = if (aFirst) a to b else b to a
    return listOf(first, first.second to first.first)
}

fun RobotCommandException.code(): Int? =
    runCatching { error["code"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() }.getOrNull()

suspend fun VacuumSession.setCarpetAreas(
    carpets: List<MapZone>,
    mapIndex: Int,
    withFlags: Boolean,
    defaultNewFlags: Long = NEW_RECT_CARPET_FLAGS,
): V1Response =
    sendCommandRaw("set_carpet_area", encodeCarpetAreaParams(carpets, mapIndex, withFlags, defaultNewFlags), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireApplied("set_carpet_area")

suspend fun VacuumSession.setThresholds(
    thresholds: List<MapZone>,
    mapIndex: Int,
    originalThresholds: List<MapZone> = emptyList(),
    legacyBlocksOnly: Boolean = false,
): V1Response {
    val method = if (legacyBlocksOnly) "app_set_door_sill_blocks" else "app_set_smart_door_sill"
    val params = if (legacyBlocksOnly) {
        encodeDoorSillBlocksParams(thresholds, mapIndex)
    } else {
        encodeThresholdParams(thresholds, mapIndex, originalThresholds)
    }
    return sendCommandRaw(method, params, timeoutMs = MAP_EDIT_TIMEOUT_MS).requireApplied(method)
}

suspend fun VacuumSession.setCliffForbiddenZones(cliffZones: List<MapZone>, mapIndex: Int): V1Response =
    sendCommandRaw("app_set_smart_cliff_forbidden", encodeCliffForbiddenParams(cliffZones, mapIndex), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireApplied("app_set_smart_cliff_forbidden")

/** `set_ignore_carpet_zone` payload: `{"map_index": id, "zone_data": [[8 coords], ...], "need_retry": 1}` (Block 19). */
internal fun encodeIgnoreCarpetZoneParams(zones: List<MapZone>, mapIndex: Int): JsonObject {
    mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
    if (zones.size > MAX_IGNORE_CARPET_ZONES) {
        throw MapEditException("Too many ignore-carpet zones: at most $MAX_IGNORE_CARPET_ZONES allowed")
    }
    return JsonObject(mapOf(
        "map_index" to JsonPrimitive(mapIndex),
        "zone_data" to JsonArray(zones.map { JsonArray(quad(it)) }),
        "need_retry" to JsonPrimitive(1),
    ))
}

suspend fun VacuumSession.setIgnoreCarpetZones(zones: List<MapZone>, mapIndex: Int): V1Response =
    sendCommandRaw("set_ignore_carpet_zone", encodeIgnoreCarpetZoneParams(zones, mapIndex), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireApplied("set_ignore_carpet_zone")

/** `set_ignore_identify_area` payload: `{"data": [[1, mapId], [2, x_mm, y_mm, type], ...], "need_retry": 1}` (cap 50). */
internal fun encodeIgnoreIdentifyAreaParams(mapIndex: Int, obstacles: List<MapObstacle>): JsonObject {
    mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
    if (obstacles.size > MAX_IGNORED_OBSTACLES) {
        throw MapEditException("Too many ignored obstacles: at most $MAX_IGNORED_OBSTACLES allowed")
    }
    val entries = buildList {
        add(JsonArray(listOf(JsonPrimitive(1), JsonPrimitive(mapIndex))))
        obstacles.forEach { obs ->
            add(JsonArray(listOf(
                JsonPrimitive(2),
                coord(obs.x),
                coord(obs.y),
                JsonPrimitive(obs.type),
            )))
        }
    }
    return withRetry(JsonArray(entries))
}

suspend fun VacuumSession.setIgnoreIdentifyArea(mapIndex: Int, obstacles: List<MapObstacle>): V1Response =
    sendData("set_ignore_identify_area", encodeIgnoreIdentifyAreaParams(mapIndex, obstacles)["data"]!!)

/** `app_ignore_dirty_objects` payload: `{"map_index": id, "data": [[x, y], ...]}`. */
internal fun encodeIgnoreDirtyObjectsParams(mapIndex: Int, points: List<Pair<Int, Int>>): JsonObject {
    mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
    return JsonObject(mapOf(
        "map_index" to JsonPrimitive(mapIndex),
        "data" to JsonArray(points.map { (x, y) -> JsonArray(listOf(coord(x), coord(y))) }),
    ))
}

suspend fun VacuumSession.ignoreDirtyObjects(mapIndex: Int, points: List<Pair<Int, Int>>): V1Response =
    sendCommandRaw("app_ignore_dirty_objects", encodeIgnoreDirtyObjectsParams(mapIndex, points), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireOk("app_ignore_dirty_objects")

/** `sync_rooms_info` payload: `[{"id": "<iotRoomId>", "name": "<name>"}, ...]`, sent before `name_segment`. */
internal fun encodeSyncRoomsInfoParams(rooms: List<Pair<String, String>>): List<JsonObject> =
    rooms.map { (id, name) ->
        JsonObject(mapOf("id" to JsonPrimitive(id), "name" to JsonPrimitive(name)))
    }

suspend fun VacuumSession.syncRoomsInfo(rooms: List<Pair<String, String>>): V1Response =
    sendCommand("sync_rooms_info", encodeSyncRoomsInfoParams(rooms)).requireOk("sync_rooms_info")

suspend fun VacuumSession.mergeSegment(segmentA: Int, segmentB: Int): V1Response =
    sendData("merge_segment", mergeSegmentData(segmentA, segmentB))

suspend fun VacuumSession.splitSegment(segment: Int, xA: Int, yA: Int, xB: Int, yB: Int): V1Response =
    sendData("split_segment", splitSegmentData(segment, xA, yA, xB, yB))

suspend fun VacuumSession.setSegmentGroundMaterial(
    segment: Int,
    materialId: Int,
    direction: Int?,
    includeDirection: Boolean = true,
): V1Response =
    sendCommandRaw("set_segment_ground_material", encodeGroundMaterialParams(segment, materialId, direction, includeDirection), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireOk("set_segment_ground_material")

suspend fun VacuumSession.nameSegment(table: List<SegmentEntry>): V1Response =
    sendData("name_segment", nameSegmentData(table))

/*
 * Map management, from a capture of the official app on the S8 Pro Ultra (2026-09-29): rename,
 * delete, then map again. None used need_retry or start/end_edit_map, and each answered ["ok"]
 * within a second. After del_map the map list was empty, and app_start_build_map was sent only
 * then; the robot reported state 29 for the mapping run.
 */

internal const val MAX_MAP_NAME_UTF8_BYTES = 29

/**
 * Map names are validated by UTF-8 byte length (1..29 bytes, `< 30`), allowing non-ASCII names
 * like "Kælder" where `length` is the UTF-8 byte count.
 */
fun mapNameBlocker(name: String): String? {
    val clean = name.trim()
    return when {
        clean.isEmpty() -> "Give the map a name"
        clean.encodeToByteArray().size > MAX_MAP_NAME_UTF8_BYTES -> "Map names must be under 30 UTF-8 bytes"
        else -> null
    }
}

/** `[{"length": <utf8Bytes>, "multi_map": 0, "name": "Test"}]` */
internal fun encodeNameMultiMapParams(mapFlag: Int, name: String): List<JsonObject> {
    val clean = name.trim()
    mapNameBlocker(clean)?.let { throw MapEditException(it) }
    return listOf(JsonObject(mapOf(
        "length" to JsonPrimitive(clean.encodeToByteArray().size),
        "multi_map" to JsonPrimitive(mapFlag),
        "name" to JsonPrimitive(clean),
    )))
}

suspend fun VacuumSession.nameMultiMap(mapFlag: Int, name: String): V1Response =
    sendCommand("name_multi_map", encodeNameMultiMapParams(mapFlag, name)).requireOk("name_multi_map")

/** `[mapFlag]`. Deletes the map with its rooms, names, zones, walls, carpets and thresholds. */
suspend fun VacuumSession.deleteMap(mapFlag: Int): V1Response =
    sendCommand("del_map", listOf(JsonPrimitive(mapFlag))).requireOk("del_map")

/** Starts a mapping run (the official app's quick mapping). Captured with 0 and with 2 saved maps. */
suspend fun VacuumSession.startBuildMap(): V1Response =
    sendCommand("app_start_build_map").requireOk("app_start_build_map")

/** Starts a full clean while building a new floor map (`app_start [{"use_new_map": 1}]`). */
internal fun cleanNewMapParams(): List<JsonObject> =
    listOf(JsonObject(mapOf("use_new_map" to JsonPrimitive(1))))

suspend fun VacuumSession.startCleanNewMap(): V1Response =
    sendCommand("app_start", cleanNewMapParams()).requireOk("app_start")

/** Resets the currently loaded map (`reset_map []`). */
suspend fun VacuumSession.resetMap(): V1Response =
    sendCommand("reset_map").requireOk("reset_map")

/** Unsaved-map action (`app_update_unsave_map {"update": 0|1|2|3}`: 0 discard, 1 overwrite, 2 save new, 3 cancel). */
internal fun updateUnsavedMapParams(action: Int): JsonObject =
    JsonObject(mapOf("update" to JsonPrimitive(action)))

suspend fun VacuumSession.updateUnsavedMap(action: Int): V1Response =
    sendCommandRaw("app_update_unsave_map", updateUnsavedMapParams(action), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireOk("app_update_unsave_map")

/*
 * Multiple maps, from a second capture (2026-09-29, max_multi_map 4): the official app switched
 * maps with load_multi_map in the need_retry form, and saved a freshly built map with
 * manual_segment_map {"map_flag": -1} after stopping the mapping run. The robot filed it under the
 * next free mapFlag and answered [1] after ~7 s. The app followed each load with a
 * retry_request; the robot had already switched by then (map_status changed first), so it is not
 * sent here.
 */

/** `{"data": [mapFlag], "need_retry": 1}` */
internal fun encodeLoadMultiMapParams(mapFlag: Int): JsonObject = withRetry(loadMultiMapData(mapFlag))

internal fun loadMultiMapData(mapFlag: Int): JsonArray = JsonArray(listOf(JsonPrimitive(mapFlag)))

suspend fun VacuumSession.loadMultiMap(mapFlag: Int): V1Response =
    sendData("load_multi_map", loadMultiMapData(mapFlag))

/** map_flag -1: store the map just built as a new map. */
internal const val NEW_MAP_FLAG = -1

/** `[{"map_flag": -1}]` */
internal fun encodeSaveNewMapParams(): List<JsonObject> =
    listOf(JsonObject(mapOf("map_flag" to JsonPrimitive(NEW_MAP_FLAG))))

suspend fun VacuumSession.saveNewMap(): V1Response =
    sendCommand("manual_segment_map", encodeSaveNewMapParams(), timeoutMs = SAVE_NEW_MAP_TIMEOUT_MS)
        .requireOk("manual_segment_map")

/** The captured manual_segment_map answer took 7 s; the robot splits the new map into rooms. */
private const val SAVE_NEW_MAP_TIMEOUT_MS = 60_000L

/*
 * Floor settings, from a third capture (2026-09-29 17:28-17:33). Turning multi-level maps off sent
 * set_lab_status with the map to keep as reserve_map; the robot deleted every other map. Turning
 * it back on sent lab_status 3 alone, then set_switch_map_mode {"mode": 1}. Status reports both
 * as lab_status and switch_map_mode.
 *
 * A robot that never met the official app reports lab_status 0 and refuses manual_segment_map
 * with "The Lab Status is disable" (S8 on 02.33.88, issue #17). A Qrevo S5V on the same firmware
 * took the plain `[{"lab_status": 1}]` (local_roborock_server issue #148).
 */

/** `{"data": [{"lab_status": 1, "reserve_map": 0}], "need_retry": 1}`, or without reserve_map when turning it on. */
internal fun encodeSetLabStatusParams(labStatus: Int, reserveMap: Int?): JsonObject =
    withRetry(labStatusData(labStatus, reserveMap))

internal fun labStatusData(labStatus: Int, reserveMap: Int?): JsonArray =
    JsonArray(listOf(JsonObject(buildMap {
        put("lab_status", JsonPrimitive(labStatus))
        reserveMap?.let { put("reserve_map", JsonPrimitive(it)) }
    })))

/**
 * The `map_info` entries of get_multi_maps_list. An unnamed map must still be listed: saving zones
 * relies on the count being right. Each map lists its on-robot backup under `bak_maps`.
 */
internal fun parseFloorMapList(mapInfo: JsonArray): List<FloorMap> = mapInfo.mapNotNull { elem ->
    val o = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
    val flag = o["mapFlag"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
    val name = o["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "Map ${flag + 1}"
    val backup = runCatching { o["bak_maps"]?.jsonArray?.firstOrNull()?.jsonObject }.getOrNull()
    FloorMap(
        name = name,
        mapFlag = flag,
        savedAt = o["add_time"]?.jsonPrimitive?.longOrNull,
        backupAt = backup?.get("add_time")?.jsonPrimitive?.longOrNull,
    )
}

/*
 * On-robot map backups, from captures of the official app on the S8 Pro Ultra (2026-10-28, with
 * multi-level maps on and off). The robot keeps one backup per saved map (max_bak_map 1), listed
 * under the map as bak_maps. Backing up replaces it. Restoring put the map back as it was at backup
 * time: a no-go zone added after the backup was gone again, a wall in the backup stayed. Neither
 * used need_retry or start/end_edit_map. The older get_recover_maps answers unknown_method on the
 * S8 and on the Qrevo Curv 2 Flow.
 */

/** `{"map_index": 0}`, or `{"is_bak": 1, "map_index": 0}` for the map's backup. */
internal fun savedMapParams(mapFlag: Int, backup: Boolean): JsonObject = JsonObject(buildMap {
    if (backup) put("is_bak", JsonPrimitive(1))
    put("map_index", JsonPrimitive(mapFlag))
})

/** `{"map_flag": 0}`, the form manual_bak_map and recover_multi_map were captured with. */
internal fun encodeMapFlagParams(mapFlag: Int): JsonObject = JsonObject(mapOf("map_flag" to JsonPrimitive(mapFlag)))

/** Replaces [mapFlag]'s backup with the map as it is now. Answered ["ok"] within 2 s. */
suspend fun VacuumSession.backupMap(mapFlag: Int): V1Response =
    sendCommandRaw("manual_bak_map", encodeMapFlagParams(mapFlag), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireOk("manual_bak_map")

/** Puts [mapFlag] back to its backup. Answered ["ok"] after about 2.5 s, map_status passing 19. */
suspend fun VacuumSession.restoreMapBackup(mapFlag: Int): V1Response =
    sendCommandRaw("recover_multi_map", encodeMapFlagParams(mapFlag), timeoutMs = MAP_EDIT_TIMEOUT_MS)
        .requireOk("recover_multi_map")

suspend fun VacuumSession.setLabStatus(labStatus: Int, reserveMap: Int?): V1Response =
    sendData("set_lab_status", labStatusData(labStatus, reserveMap))

/** `{"mode": 0}` recognise the floor automatically, `{"mode": 1}` pick it by hand. */
internal fun encodeSwitchMapModeParams(mode: Int): JsonObject = JsonObject(mapOf("mode" to JsonPrimitive(mode)))

suspend fun VacuumSession.setSwitchMapMode(mode: Int): V1Response =
    sendCommandRaw("set_switch_map_mode", encodeSwitchMapModeParams(mode)).requireOk("set_switch_map_mode")

/** Map edits make the robot rewrite its map; the captured final answers took 2-4 s. */
private const val MAP_EDIT_TIMEOUT_MS = 20_000L
