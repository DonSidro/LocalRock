package com.kodraliu.localrock.shared.vacuum.map

private const val BIT_USER_MODIFIED = 1L shl 0
private const val USER_SET_INDEX_MASK = 0x3FL shl 1
private const val CARPET_ID_SHIFT = 7
private const val CARPET_ID_MASK = 0xFFL
private const val BIT_DEEP_CLEAN = 1L shl 15
private const val BIT_ADD_PRESSURE = 1L shl 16
private const val PRIORITY_SHIFT = 17
private const val PRIORITY_MASK = 0x7L
private const val CLEAN_MODE_SHIFT = 20
private const val CLEAN_MODE_MASK = 0x7L
private const val BIT_LONG_HAIRED = 1L shl 23
private const val BIT_SIDE_BRUSH_LIFT = 1L shl 24
private const val BIT_DETECT_WIRE = 1L shl 25
private const val SHAPE_SHIFT = 26
private const val SHAPE_MASK = 0x7L
private const val PILE_TYPE_SHIFT = 29
private const val PILE_TYPE_MASK = 0x7L
private const val U32_MASK = 0xFFFFFFFFL

const val CARPET_PRIORITY_OFF = 0
const val CARPET_PRIORITY_FIRST = 1
const val CARPET_PRIORITY_CROSS = 2

const val CARPET_CLEAN_AVOID = 0
const val CARPET_CLEAN_RISE = 1
const val CARPET_CLEAN_IGNORE = 2
const val CARPET_CLEAN_DYNAMIC = 3

const val CUSTOM_CARPET_ID_MIN = 206
const val CUSTOM_CARPET_ID_MAX = 255

/** Decoded per-carpet custom cleaning settings stored in legacy RRMap Block 39's 32-bit `flags`. */
data class CarpetCustomSettings(
    val customEnabled: Boolean = false,
    val carpetId: Int = 0,
    val cleanMode: Int = CARPET_CLEAN_RISE,
    val priorityClean: Int = CARPET_PRIORITY_OFF,
    val addPressure: Boolean = true,
    val deepClean: Boolean = false,
    val longHaired: Boolean = false,
    val sideBrushLift: Boolean = false,
    val detectWire: Boolean = false,
    val shape: Int = 0,
    val pileType: Int = 0,
)

fun extractCarpetId(flags: Long?): Int =
    if (flags == null) 0 else ((flags ushr CARPET_ID_SHIFT) and CARPET_ID_MASK).toInt()

fun decodeCarpetFlags(flags: Long?): CarpetCustomSettings {
    val raw = (flags ?: 0L) and U32_MASK
    val custom = (raw and BIT_USER_MODIFIED) != 0L
    val id = ((raw ushr CARPET_ID_SHIFT) and CARPET_ID_MASK).toInt()
    val shape = ((raw ushr SHAPE_SHIFT) and SHAPE_MASK).toInt()
    if (!custom) {
        return CarpetCustomSettings(
            customEnabled = false,
            carpetId = id,
            shape = shape,
        )
    }
    return CarpetCustomSettings(
        customEnabled = true,
        carpetId = id,
        cleanMode = ((raw ushr CLEAN_MODE_SHIFT) and CLEAN_MODE_MASK).toInt(),
        priorityClean = ((raw ushr PRIORITY_SHIFT) and PRIORITY_MASK).toInt(),
        addPressure = (raw and BIT_ADD_PRESSURE) != 0L,
        deepClean = (raw and BIT_DEEP_CLEAN) != 0L,
        longHaired = (raw and BIT_LONG_HAIRED) != 0L,
        sideBrushLift = (raw and BIT_SIDE_BRUSH_LIFT) != 0L,
        detectWire = (raw and BIT_DETECT_WIRE) != 0L,
        shape = shape,
        pileType = ((raw ushr PILE_TYPE_SHIFT) and PILE_TYPE_MASK).toInt(),
    )
}

/**
 * Encodes [settings] into a 32-bit Block 39 `flags` value while preserving [baseFlags]'s shape
 * (bits 26..28), `userSetIndex` (bits 1..6), and existing `carpetId` (bits 7..14), or allocating
 * an unused custom ID in `206..255` when customizing a newly drawn carpet.
 */
fun encodeCarpetFlags(
    baseFlags: Long?,
    settings: CarpetCustomSettings,
    existingCarpetIds: Set<Int> = emptySet(),
): Long {
    val base = (baseFlags ?: 0L) and U32_MASK
    val preservedIndex = base and USER_SET_INDEX_MASK
    val existingId = ((base ushr CARPET_ID_SHIFT) and CARPET_ID_MASK).toInt()
    val preservedShape = ((base ushr SHAPE_SHIFT) and SHAPE_MASK)
    if (!settings.customEnabled) {
        if (existingId == 0 && preservedShape == 0L && preservedIndex == 0L) {
            return INHERIT_GLOBAL_CARPET_FLAGS
        }
        return (preservedIndex or
            ((existingId.toLong() and CARPET_ID_MASK) shl CARPET_ID_SHIFT) or
            (preservedShape shl SHAPE_SHIFT)) and U32_MASK
    }
    val resolvedId = when {
        existingId > 0 -> existingId
        settings.carpetId > 0 -> settings.carpetId
        else -> (CUSTOM_CARPET_ID_MIN..CUSTOM_CARPET_ID_MAX).firstOrNull { it !in existingCarpetIds }
            ?: CUSTOM_CARPET_ID_MIN
    }
    var out = BIT_USER_MODIFIED or preservedIndex
    out = out or ((resolvedId.toLong() and CARPET_ID_MASK) shl CARPET_ID_SHIFT)
    if (settings.deepClean) out = out or BIT_DEEP_CLEAN
    if (settings.addPressure) out = out or BIT_ADD_PRESSURE
    out = out or ((settings.priorityClean.toLong() and PRIORITY_MASK) shl PRIORITY_SHIFT)
    out = out or ((settings.cleanMode.toLong() and CLEAN_MODE_MASK) shl CLEAN_MODE_SHIFT)
    if (settings.longHaired) out = out or BIT_LONG_HAIRED
    if (settings.sideBrushLift) out = out or BIT_SIDE_BRUSH_LIFT
    if (settings.detectWire) out = out or BIT_DETECT_WIRE
    out = out or (preservedShape shl SHAPE_SHIFT)
    val pile = if (settings.longHaired && settings.pileType == 0) 1 else settings.pileType
    out = out or ((pile.toLong() and PILE_TYPE_MASK) shl PILE_TYPE_SHIFT)
    return out and U32_MASK
}

fun carpetSettingsSummary(flags: Long?): String {
    val decoded = decodeCarpetFlags(flags)
    if (!decoded.customEnabled) return "Global carpet settings"
    val modeText = if (decoded.priorityClean == CARPET_PRIORITY_CROSS) {
        "Cross"
    } else {
        when (decoded.cleanMode) {
            CARPET_CLEAN_AVOID -> "Avoid"
            CARPET_CLEAN_RISE -> "Vacuum only"
            CARPET_CLEAN_IGNORE -> "Vac & mop"
            CARPET_CLEAN_DYNAMIC -> "Dynamic lift"
            else -> "Mode ${decoded.cleanMode}"
        }
    }
    return "Custom · $modeText"
}

/**
 * Compares the user-editable Block 39 flag fields between [expected] and [actual], ignoring
 * firmware-assigned `carpetId` (`bits 7..14`) and `userSetIndex` (`bits 1..6`).
 */
fun carpetUserFlagsMatch(expected: Long?, actual: Long?): Boolean {
    if (expected == null || actual == null) return true
    val e = decodeCarpetFlags(expected)
    val a = decodeCarpetFlags(actual)
    if (e.customEnabled != a.customEnabled || e.shape != a.shape) return false
    if (!e.customEnabled) return true
    return e.cleanMode == a.cleanMode &&
        e.priorityClean == a.priorityClean &&
        e.addPressure == a.addPressure &&
        e.deepClean == a.deepClean &&
        e.longHaired == a.longHaired &&
        e.sideBrushLift == a.sideBrushLift &&
        e.detectWire == a.detectWire
}
