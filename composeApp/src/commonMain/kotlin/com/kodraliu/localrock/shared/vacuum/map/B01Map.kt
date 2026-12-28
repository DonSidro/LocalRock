package com.kodraliu.localrock.shared.vacuum.map

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber


@Serializable
internal data class B01RobotMap(
    @ProtoNumber(1) val mapType: Int = 0,
    @ProtoNumber(2) val mapExtInfo: B01MapExtInfo? = null,
    @ProtoNumber(3) val mapHead: B01MapHeadInfo? = null,
    @ProtoNumber(4) val mapData: B01MapDataInfo? = null,
    @ProtoNumber(12) val roomDataInfo: List<B01RoomDataInfo> = emptyList(),
)

@Serializable
internal data class B01MapExtInfo(
    @ProtoNumber(1) val taskBeginDate: Int = 0,
    @ProtoNumber(2) val mapUploadDate: Int = 0,
    @ProtoNumber(3) val mapValid: Int = 0,
    @ProtoNumber(4) val radian: Int = 0,
    @ProtoNumber(5) val force: Int = 0,
    @ProtoNumber(6) val cleanPath: Int = 0,
    @ProtoNumber(7) val boudaryInfo: B01MapBoundaryInfo? = null,
    @ProtoNumber(8) val mapVersion: Int = 0,
    @ProtoNumber(9) val mapValueType: Int = 0,
)

@Serializable
internal data class B01MapBoundaryInfo(
    @ProtoNumber(1) val mapMd5: String = "",
    @ProtoNumber(2) val vMinX: Int = 0,
    @ProtoNumber(3) val vMaxX: Int = 0,
    @ProtoNumber(4) val vMinY: Int = 0,
    @ProtoNumber(5) val vMaxY: Int = 0,
)

@Serializable
internal data class B01MapHeadInfo(
    @ProtoNumber(1) val mapHeadId: Int = 0,
    @ProtoNumber(2) val sizeX: Int = 0,
    @ProtoNumber(3) val sizeY: Int = 0,
    @ProtoNumber(4) val minX: Float = 0f,
    @ProtoNumber(5) val minY: Float = 0f,
    @ProtoNumber(6) val maxX: Float = 0f,
    @ProtoNumber(7) val maxY: Float = 0f,
    @ProtoNumber(8) val resolution: Float = 0f,
)

@Serializable
internal data class B01MapDataInfo(
    @ProtoNumber(1) val mapData: ByteArray = ByteArray(0),
) {
    override fun equals(other: Any?): Boolean =
        other is B01MapDataInfo && mapData.contentEquals(other.mapData)
    override fun hashCode(): Int = mapData.contentHashCode()
}

@Serializable
internal data class B01RoomDataInfo(
    @ProtoNumber(1) val roomId: Int = 0,
    @ProtoNumber(2) val roomName: String = "",
    @ProtoNumber(3) val roomTypeId: Int = 0,
    @ProtoNumber(4) val meterialId: Int = 0,
    @ProtoNumber(5) val cleanState: Int = 0,
    @ProtoNumber(6) val roomClean: Int = 0,
    @ProtoNumber(7) val roomCleanIndex: Int = 0,
    @ProtoNumber(8) val roomNamePos: B01DevicePointInfo? = null,
    @ProtoNumber(10) val colorId: Int = 0,
    @ProtoNumber(11) val floorDirection: Int = 0,
    @ProtoNumber(12) val globalSeq: Int = 0,
)

@Serializable
internal data class B01DevicePointInfo(
    @ProtoNumber(1) val x: Float = 0f,
    @ProtoNumber(2) val y: Float = 0f,
)


data class ParsedMap(
    val width: Int,
    val height: Int,

    val grid: ByteArray,
    val rooms: List<ParsedMapRoom>,
    val resolution: Float,
    val pixelOffsetLeft: Int = 0,
    val pixelOffsetTop: Int = 0,
    val chargerMm: ParsedMapPoint? = null,
    val robotMm: ParsedMapPoint? = null,
    val pathMm: List<ParsedMapPoint> = emptyList(),
    val noGoZones: List<MapZone> = emptyList(),
    val noMopZones: List<MapZone> = emptyList(),
    val mopOnlyZones: List<MapZone> = emptyList(),
    val cliffZones: List<MapZone> = emptyList(),
    val virtualWalls: List<VirtualWall> = emptyList(),
    /** Segment id -> raw Roborock floor material id (see [FloorMaterial]). Legacy block 24. */
    val segmentMaterials: Map<Int, Int> = emptyMap(),
    /** Segment id -> wood direction in degrees (0 or 90). Legacy block 32. */
    val segmentMaterialDirections: Map<Int, Int> = emptyMap(),
    /**
     * Legacy block types that carry map restrictions this app does not model yet (for example
     * no-vacuum areas or door sills) and hold at least one entry. Editing code checks this before
     * sending `save_map`, which replaces the robot's whole restriction set.
     */
    val unmodeledRestrictionBlocks: Set<Int> = emptySet(),
    val format: MapFormat = MapFormat.B01,
    /** Carpet areas (legacy block 22, or block 39 with each carpet's flags when the map has it). */
    val carpetAreas: List<MapZone> = emptyList(),
    /** Ignore-carpet zones (legacy block 19, `set_ignore_carpet_zone`). */
    val ignoreCarpetZones: List<MapZone> = emptyList(),
    /** The map stores carpet flags (block 39), so set_carpet_area must send them back. */
    val carpetFlagsPresent: Boolean = false,
    /** Thresholds / door sills drawn in the Roborock app (legacy block 28). Shown, not edited. */
    val thresholds: List<MapZone> = emptyList(),
    /** Obstacles the robot recognised (legacy blocks 13-16). Shown, not edited. */
    val obstacles: List<MapObstacle> = emptyList(),

    /** Existing furniture from legacy block 25, kept separately from restrictions and obstacles. */
    val furnitureBlocks: List<MapFurnitureBlock> = emptyList(),

    val originalGrid: ByteArray? = null,
    /** The cruise points of a Cruise or Pet Patrol run record (legacy blocks 37 and 38), in visiting order. */
    val patrolPoints: List<PatrolPoint> = emptyList(),
    /** Pet sightings recorded during a Find My Pet patrol (legacy block 38), also included in [patrolPoints]. */
    val petPatrolPoints: List<PatrolPoint> = emptyList(),
    /** The `task_id` that `get_patrol_photo` takes for [patrolPoints], from the same block. */
    val patrolTaskId: Long? = null,
    /** Per path point: bit 1 is a trip to wash the mop. Empty if unknown. */
    val pathFlags: List<Int> = emptyList(),
    /** One byte per grid cell, 1 where the robot has seen carpet; null if the map has none. */
    val carpetMask: ByteArray? = null,
    /** Room polygons of the floor-plan look (legacy block 55), in the image's own cell frame; empty if the map has none. */
    val zoneLines: List<FloorPlanZone> = emptyList(),
    /** Areas the user removed with the official Remove tool (legacy block 47), in robot millimetres; nothing is drawn inside them. */
    val eraserZones: List<MapZone> = emptyList(),
) {
    val furniture: List<MapFurniture> by lazy { furnitureBlocks.flatMap { it.records } }
    val floorCells: Int by lazy { grid.count { it.toInt() != 0 && it.toInt() != 127 } }
    val wallCells: Int by lazy { grid.count { (it.toInt() and 0xff) == 127 } }

    /** One flag per grid cell, true where an eraser zone covers the cell's centre; null when the map has no eraser zone. */
    val erasedCells: BooleanArray? by lazy { if (eraserZones.isEmpty()) null else erasedCellMask(this) }

    /** Rooms whose every cell is erased: they are not drawn, labelled or picked. */
    val erasedRoomIds: Set<Int> by lazy {
        val erased = erasedCells ?: return@lazy emptySet()
        val total = HashMap<Int, Int>()
        val gone = HashMap<Int, Int>()
        for (i in grid.indices) {
            val id = rawRoomIdAtCell(i) ?: continue
            total[id] = (total[id] ?: 0) + 1
            if (erased[i]) gone[id] = (gone[id] ?: 0) + 1
        }
        total.filter { (id, n) -> gone[id] == n }.keys
    }

    override fun equals(other: Any?): Boolean =
        other is ParsedMap && other.width == width && other.height == height &&
            other.grid.contentEquals(grid) && other.rooms == rooms &&
            other.chargerMm == chargerMm && other.robotMm == robotMm &&
            other.pathMm == pathMm &&
            other.noGoZones == noGoZones && other.noMopZones == noMopZones &&
            other.mopOnlyZones == mopOnlyZones && other.cliffZones == cliffZones &&
            other.virtualWalls == virtualWalls &&
            other.segmentMaterials == segmentMaterials &&
            other.segmentMaterialDirections == segmentMaterialDirections &&
            other.unmodeledRestrictionBlocks == unmodeledRestrictionBlocks &&
            other.format == format &&
            other.carpetAreas == carpetAreas &&
            other.ignoreCarpetZones == ignoreCarpetZones &&
            other.thresholds == thresholds &&
            other.pathFlags == pathFlags &&
            other.obstacles == obstacles &&
            other.patrolPoints == patrolPoints && other.patrolTaskId == patrolTaskId &&
            other.zoneLines == zoneLines && other.eraserZones == eraserZones &&
            (carpetMask?.contentEquals(other.carpetMask ?: ByteArray(0)) ?: (other.carpetMask == null)) &&
            other.furnitureBlocks == furnitureBlocks

    override fun hashCode(): Int {
        var r = width
        r = 31 * r + height
        r = 31 * r + grid.contentHashCode()
        r = 31 * r + rooms.hashCode()
        r = 31 * r + (chargerMm?.hashCode() ?: 0)
        r = 31 * r + (robotMm?.hashCode() ?: 0)
        r = 31 * r + pathMm.hashCode()
        r = 31 * r + noGoZones.hashCode()
        r = 31 * r + noMopZones.hashCode()
        r = 31 * r + mopOnlyZones.hashCode()
        r = 31 * r + cliffZones.hashCode()
        r = 31 * r + virtualWalls.hashCode()
        r = 31 * r + segmentMaterials.hashCode()
        r = 31 * r + segmentMaterialDirections.hashCode()
        r = 31 * r + unmodeledRestrictionBlocks.hashCode()
        r = 31 * r + format.hashCode()
        r = 31 * r + carpetAreas.hashCode()
        r = 31 * r + ignoreCarpetZones.hashCode()
        r = 31 * r + thresholds.hashCode()
        r = 31 * r + pathFlags.hashCode()
        r = 31 * r + obstacles.hashCode()
        r = 31 * r + furnitureBlocks.hashCode()
        r = 31 * r + zoneLines.hashCode()
        r = 31 * r + eraserZones.hashCode()
        r = 31 * r + (carpetMask?.contentHashCode() ?: 0)
        return r
    }
}

/** Which wire format a map came from. Only [LEGACY] maps carry editable restrictions. */
enum class MapFormat { LEGACY, B01 }

/**
 * Roborock floor material ids as used by `set_segment_ground_material` and map block 24.
 * Only the ids seen on the S8 Pro Ultra's map and in captures of the official app are listed
 * (0 default, 3 wood, 4 tile), plus 2 carpet: a Qrevo 3 Pro's map reports 2 for its fully
 * carpeted rooms (#26). Carpet is read only, since setting it has not been captured. The robot
 * may report others, which callers must show as unknown rather than overwrite.
 */
enum class FloorMaterial(val id: Int) {
    DEFAULT(0),
    CARPET(2),
    WOOD(3),
    TILE(4);

    companion object {
        fun fromId(id: Int): FloorMaterial? = entries.firstOrNull { it.id == id }
    }
}

/** A persistent virtual wall: a line segment in robot millimetres (legacy block 10). */
data class VirtualWall(
    val x0: Int, val y0: Int,
    val x1: Int, val y1: Int,
)

enum class ZoneKind { NO_GO, NO_MOP, MOP_ONLY, CLIFF, CARPET, IGNORE_CARPET, THRESHOLD, ERASER }

const val DOOR_SILL_TYPE_SMART = 1
const val DOOR_SILL_TYPE_REAL = 2
const val DOOR_SILL_TYPE_DELETED_HIGH = 3

/** Door-sill / ramp passability and height metadata parsed from legacy blocks 28, 31, 49, and 99. */
data class DoorSillMeta(
    val sillType: Int = DOOR_SILL_TYPE_REAL,
    val sides: List<Int>? = null,
    val attrs: Int? = null,
    val sideHeights: List<Int>? = null,
    val dataType: Int? = null,
    val heightMm: Int? = null,
    val fromRobot: Boolean = false,
    val originIndex: Int? = null,
) {
    val isHighSill: Boolean
        get() = sillType == DOOR_SILL_TYPE_REAL && sides?.any { it == 1 } == true
}

/*
 * Carpet flags, captured 2026-09-29 on an S8 Pro Ultra: the official app sent 0x06338000 for a new
 * round carpet and 0x02338000 for a new rectangular one. Bits 26..28 encode the 3-bit carpet shape
 * (0 = rectangle, 1 = round); Custom Carpet Clean models without CarpetShapeType default new carpets to 0.
 */
const val CARPET_FLAG_ROUND = 0x04000000L
private const val CARPET_SHAPE_SHIFT = 26
private const val CARPET_SHAPE_MASK = 7L
private const val CARPET_SHAPE_ROUND = 1L
const val NEW_ROUND_CARPET_FLAGS = 0x06338000L
const val NEW_RECT_CARPET_FLAGS = 0x02338000L
const val INHERIT_GLOBAL_CARPET_FLAGS = 0L

/**
 * A persistent map restriction: a quadrilateral (four corners) stored in robot **millimetre**
 * coordinates — the same space as [ParsedMapPoint] (charger/robot/path). Convert a corner to a
 * local map pixel with `(mm / 50) - pixelOffset`, mirroring the renderer's marker transform.
 *
 * The Roborock format allows arbitrary quadrilaterals (the official app can rotate zones), so the
 * four corners must be kept exactly as read and never re-derived from the bounds. Zones the editor
 * creates are axis-aligned rectangles with corners in the order the robot itself uses: top-left,
 * top-right, bottom-right, bottom-left in robot space (Y grows upwards).
 */
data class MapZone(
    val x0: Int, val y0: Int,
    val x1: Int, val y1: Int,
    val x2: Int, val y2: Int,
    val x3: Int, val y3: Int,
    val kind: ZoneKind,
    /**
     * Carpet flags from map block 39, sent back unchanged in set_carpet_area. The robot fills in
     * low bits itself (0x06338000 sent was stored as 0x0633E700), so they must not be rebuilt.
     */
    val flags: Long? = null,
    /** Lossless door-sill / ramp metadata from blocks 28, 31, 49, and 99. */
    val sillMeta: DoorSillMeta? = null,
    /** Block 47 leading u32 removal-zone type (0 for user-added areas, non-zero for AI areas). */
    val eraserType: Int = 0,
) {
    /** A round carpet: stored as its bounding square with shape code 1 in bits 26..28. */
    val isRoundCarpet: Boolean
        get() = kind == ZoneKind.CARPET && flags != null && ((flags ushr CARPET_SHAPE_SHIFT) and CARPET_SHAPE_MASK) == CARPET_SHAPE_ROUND

    /** Axis-aligned bounds in mm, tolerant of arbitrary corner ordering. */
    val minXmm: Int get() = minOf(x0, x1, x2, x3)
    val minYmm: Int get() = minOf(y0, y1, y2, y3)
    val maxXmm: Int get() = maxOf(x0, x1, x2, x3)
    val maxYmm: Int get() = maxOf(y0, y1, y2, y3)

    companion object {
        /** Build an axis-aligned rectangle zone from two opposite corners in mm. */
        fun rect(axMm: Int, ayMm: Int, bxMm: Int, byMm: Int, kind: ZoneKind): MapZone {
            val loX = minOf(axMm, bxMm); val hiX = maxOf(axMm, bxMm)
            val loY = minOf(ayMm, byMm); val hiY = maxOf(ayMm, byMm)
            return MapZone(
                x0 = loX, y0 = hiY,   // top-left
                x1 = hiX, y1 = hiY,   // top-right
                x2 = hiX, y2 = loY,   // bottom-right
                x3 = loX, y3 = loY,   // bottom-left
                kind = kind,
            )
        }
    }
}

data class ParsedMapRoom(
    val id: Int,
    val name: String,
    val labelNormX: Float? = null,
    val labelNormY: Float? = null,
    /** How many cells of the room run across the map at its label, so a name can be fitted inside it. */
    val labelSpanCells: Int? = null,
    val labelSpanCellsY: Int? = null,
    /** The room type the robot keeps for this room (see RoomType); null when its table has no tag column or no entry. */
    val tag: Int? = null,
    /** The robot's room table has an entry for this room, so it counts as named even without a tag column. */
    val inRoomTable: Boolean = false,
)

/** One cruise point: where the robot stopped (robot mm), its result code and the ids of the photos it took there. */
data class PatrolPoint(val x: Int, val y: Int, val result: Int, val photoIds: List<String>)

/** One vertex of a floor-plan polygon in whole cells of the image frame (col = x/50 - left, row = y/50 - top); [type] 1 outer wall, 2 inner edge, 3 door. */
data class FloorPlanPoint(val x: Int, val y: Int, val type: Int)

/** One room's closed rectilinear outline (legacy block 55); [segment] is the room id, the last point joins the first. */
data class FloorPlanZone(val segment: Int, val points: List<FloorPlanPoint>)

data class ParsedMapPoint(
    val x: Int,
    val y: Int,
    val angle: Int = 0,
)

class MapParseException(message: String) : RuntimeException(message)


/** The room under a point given in robot coordinates (mm), or null when it is on no room's floor. */
fun ParsedMap.roomAtMm(point: ParsedMapPoint): ParsedMapRoom? {
    // One grid cell is 50 mm, and grid rows count up from the bottom of the rendered map.
    // floor, not toInt: a point just left of or below the map must not round into its first cell.
    val col = kotlin.math.floor(point.x / 50f - pixelOffsetLeft).toInt()
    val row = kotlin.math.floor(point.y / 50f - pixelOffsetTop).toInt()
    if (col !in 0 until width || row !in 0 until height) return null
    return roomAtNorm((col + 0.5f) / width, 1f - (row + 0.5f) / height)
}

fun ParsedMap.roomAtNorm(normX: Float, normY: Float): ParsedMapRoom? {
    if (rooms.isEmpty()) return null
    val col = (normX * width).toInt().coerceIn(0, width - 1)
    // Undo the renderer Y-flip: normY=0 (canvas top) → grid row (height-1).
    val row = ((1f - normY) * height).toInt().coerceIn(0, height - 1)
    val idx = row * width + col
    if (erasedCells?.get(idx) == true) return null

    if (originalGrid != null) {
        // Legacy: (byte >> 3) & 0x1f encodes room ID per pixel.
        val v = originalGrid[idx].toInt() and 0xff
        if ((v and 0x07) != 7) return null  // outside, wall or an unscanned cell
        val roomId = (v ushr 3) and 0x1f
        return if (roomId > 0) rooms.find { it.id == roomId } else null
    }

    // B01 as parsed: 0 = outside, 127 = wall, 128 = unassigned floor, 1-126 = segment ID.
    val v = grid[idx].toInt() and 0xff
    if (v == 0 || v == 127) return null
    if (v != 128) rooms.find { it.id == v }?.let { return it }

    // Unassigned floor or unmatched segment — fall back to nearest labelled room.
    return rooms
        .filter { it.labelNormX != null && it.labelNormY != null && it.id !in erasedRoomIds }
        .minByOrNull { r ->
            val dx = r.labelNormX!! - normX
            val dy = r.labelNormY!! - normY
            dx * dx + dy * dy
        }
}

/**
 * The room id stored for one grid cell, or null where the cell belongs to no room's floor (outside,
 * a wall, or floor the robot hasn't assigned to a room). It reads the cell the same way
 * [roomAtNorm] does for each map format, minus that function's nearest-label fallback, so a room
 * lit up on selection covers exactly the cells a tap on it would pick.
 */
fun ParsedMap.roomIdAtCell(idx: Int): Int? {
    if (idx !in grid.indices || erasedCells?.get(idx) == true) return null
    return rawRoomIdAtCell(idx)
}

private fun ParsedMap.rawRoomIdAtCell(idx: Int): Int? {
    if (idx !in grid.indices) return null
    if (originalGrid != null) {
        val v = originalGrid[idx].toInt() and 0xff
        if ((v and 0x07) != 7) return null
        return ((v ushr 3) and 0x1f).takeIf { it > 0 }
    }
    val v = grid[idx].toInt() and 0xff
    if (v == 0 || v == 127 || v == 128) return null
    return v
}


@OptIn(ExperimentalSerializationApi::class)
fun parseB01Map(bytes: ByteArray): ParsedMap {
    val proto = try {
        ProtoBuf.decodeFromByteArray(B01RobotMap.serializer(), bytes)
    } catch (e: Throwable) {
        throw MapParseException("Failed to decode B01 SCMap protobuf: ${e.message}")
    }
    val head = proto.mapHead ?: throw MapParseException("B01 map missing mapHead")
    val data = proto.mapData ?: throw MapParseException("B01 map missing mapData")
    val width = head.sizeX
    val height = head.sizeY
    if (width <= 0 || height <= 0) throw MapParseException("B01 map has zero dimensions ($width × $height)")
    val expected = width.toLong() * height
    if (data.mapData.size < expected) {
        throw MapParseException("B01 map grid is ${data.mapData.size} bytes, expected at least $expected for ${width}×${height}")
    }
    // The robot sends 127 for floor and 128 for walls, the other way round from the legacy grid the app draws.
    val grid = ByteArray(expected.toInt()) { i ->
        when (val v = data.mapData[i].toInt() and 0xff) {
            127 -> 128.toByte()
            128 -> 127.toByte()
            else -> v.toByte()
        }
    }

    // Scan raw pixels for segment IDs (values that aren't outside/wall/unassigned-floor).
    // Used as fallback centroid when roomNamePos is absent.
    val pixSumX = mutableMapOf<Int, Long>()
    val pixSumY = mutableMapOf<Int, Long>()
    val pixCount = mutableMapOf<Int, Int>()
    for (y in 0 until height) {
        for (x in 0 until width) {
            val v = grid[y * width + x].toInt() and 0xff
            if (v != 0 && v != 127 && v != 128) {
                pixSumX[v] = (pixSumX[v] ?: 0L) + x
                pixSumY[v] = (pixSumY[v] ?: 0L) + y
                pixCount[v] = (pixCount[v] ?: 0) + 1
            }
        }
    }


    val rangeX = head.maxX - head.minX
    val rangeY = head.maxY - head.minY

    val rooms = proto.roomDataInfo.map { r ->
        val pos = r.roomNamePos
        val (nx, ny) = if (pos != null && rangeX > 0f && rangeY > 0f) {
            val normX = ((pos.x - head.minX) / rangeX).coerceIn(0f, 1f)
            val normY = (1f - (pos.y - head.minY) / rangeY).coerceIn(0f, 1f)
            normX to normY
        } else {
            val key = pixCount.keys.firstOrNull { it == r.colorId && it > 0 }
                ?: pixCount.keys.firstOrNull { it == r.roomId && it > 0 }
            if (key != null) {
                val cnt = pixCount[key]!!
                val cx = (pixSumX[key]!! / cnt.toFloat() / width).coerceIn(0f, 1f)
                val cy = ((height - 1 - pixSumY[key]!! / cnt.toFloat()) / height).coerceIn(0f, 1f)
                cx to cy
            } else {
                null to null
            }
        }
        ParsedMapRoom(
            id = r.roomId,
            name = r.roomName.ifBlank { "Room ${r.roomId}" },
            labelNormX = nx,
            labelNormY = ny,
        )
    }
    return ParsedMap(
        width = width,
        height = height,
        grid = grid,
        rooms = rooms,
        resolution = head.resolution,
        format = MapFormat.B01,
    )
}

private fun erasedCellMask(map: ParsedMap): BooleanArray {
    val mask = BooleanArray(map.width * map.height)
    for (zone in map.eraserZones) {
        val xs = intArrayOf(zone.x0, zone.x1, zone.x2, zone.x3)
        val ys = intArrayOf(zone.y0, zone.y1, zone.y2, zone.y3)
        // Cell indices cover this zone's bounding box only; each is tested at its centre in millimetres.
        val colLo = (zone.minXmm / 50 - map.pixelOffsetLeft - 1).coerceIn(0, map.width)
        val colHi = (zone.maxXmm / 50 - map.pixelOffsetLeft + 2).coerceIn(0, map.width)
        val rowLo = (zone.minYmm / 50 - map.pixelOffsetTop - 1).coerceIn(0, map.height)
        val rowHi = (zone.maxYmm / 50 - map.pixelOffsetTop + 2).coerceIn(0, map.height)
        for (row in rowLo until rowHi) {
            val cy = (row + map.pixelOffsetTop) * 50 + 25
            for (col in colLo until colHi) {
                val cx = (col + map.pixelOffsetLeft) * 50 + 25
                if (insideQuad(cx, cy, xs, ys)) mask[row * map.width + col] = true
            }
        }
    }
    return mask
}

/** True when the point, in robot millimetres, lies inside any eraser zone. */
fun ParsedMap.isErasedMm(xMm: Int, yMm: Int): Boolean = eraserZones.any {
    insideQuad(xMm, yMm, intArrayOf(it.x0, it.x1, it.x2, it.x3), intArrayOf(it.y0, it.y1, it.y2, it.y3))
}

private fun insideQuad(px: Int, py: Int, xs: IntArray, ys: IntArray): Boolean {
    var inside = false
    var j = xs.size - 1
    for (i in xs.indices) {
        if ((ys[i] > py) != (ys[j] > py) &&
            px < (xs[j] - xs[i]).toLong() * (py - ys[i]) / (ys[j] - ys[i]) + xs[i]
        ) {
            inside = !inside
        }
        j = i
    }
    return inside
}
