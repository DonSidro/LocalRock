package com.kodraliu.localrock.shared.vacuum

/** The device page's bottom tabs, in official order. */
enum class MainTab { FULL, ROOM, ZONE, ROUTINE }

/** Manage Maps tool tiles, in official order. */
enum class MapTool { DIVIDE, COMBINE, REMOVE, NAME_ROOM, NO_GO, THRESHOLD, FLOOR_TYPE, CARPET, FURNITURE, SEQUENCE }

// What one robot supports, as the settings screens ask it; screens test these flags, never bit numbers.
data class Capabilities(
    // Device page.
    val mainTabs: List<MainTab>,
    val hasRoutineTab: Boolean,
    val smartPlan: Boolean,
    val petSearch: Boolean,
    val waterSlide: Boolean,
    /** Custom water slider offset (0 or 25) on robots with RNF bit 31; null without it. */
    val customWaterOffset: Int? = null,
    val fastRoute: Boolean,
    val routes: RouteGates,
    // Settings.
    val hasCarpetSettings: Boolean,
    val hasFloorSettings: Boolean,
    val hasFloorPattern: Boolean,
    val hasDockSettings: Boolean,
    val hasAutoEmptySettings: Boolean,
    val hasObstacleSettings: Boolean,
    val chargingMode: Boolean,
    val adjustedBattery: Boolean,
    val offlineMap: Boolean,
    val customDnd: Boolean,
    val multiSlotDnd: Boolean,
    val voiceAssistant: Boolean,
    val childLock: Boolean,
    val matter: Boolean,
    val remoteControl: Boolean,
    val pinNGo: Boolean,
    val cruiseHistory: Boolean,
    val firmwareUpdates: Boolean,
    val autoFirmwareUpdates: Boolean,
    val dirtMap: Boolean,
    val dock: DockCapabilities,
    // Manage Maps.
    val mapTools: Set<MapTool>,
    val mapBackup: Boolean,
    val maxRooms: Int,
    // Switches the robot reports, and the advertised bits with no control yet (ghost rows).
    val betaFeatures: List<BetaFeatureDef>,
    val unlistedFeatures: List<AdvertisedFeature>,
    val showsBetaFeatures: Boolean,
    val advertised: AdvertisedCapabilities = AdvertisedCapabilities(),
)

// Built from the model, the server's decimal featureSet and hex newFeatureSet, and the robot's own
// new_feature_info_str (robotFeatureSet), which wins once the robot has answered.
fun buildCapabilities(
    model: String?,
    featureSet: String?,
    serverFeatureSet: String?,
    robotFeatureSet: String?,
    robotIsFcc: Boolean? = null,
): Capabilities {
    val nfs = robotFeatureSet ?: serverFeatureSet
    val betaFeatures = supportedBetaFeatures(nfs)
    val unlisted = unlistedAdvertisedFeatures(nfs)
    val settings = buildSettingsCapabilities(featureSet, nfs)
    val hasRoutineTab = devicePageFlags(nfs).routineTabKnown
    val secondary = secondaryFlags(nfs, newFeatureBit(nfs, VIDEO_PATROL_FEATURE_BIT))
    val advertised = buildAdvertisedCapabilities(nfs, robotIsFcc)
    val maps = buildMapCapabilities(featureSet, nfs, advertised)
    return Capabilities(
        mainTabs = listOf(MainTab.FULL, MainTab.ROOM, MainTab.ZONE) + if (hasRoutineTab) listOf(MainTab.ROUTINE) else emptyList(),
        hasRoutineTab = hasRoutineTab,
        smartPlan = isSmartPlanSupported(nfs),
        petSearch = isPetSearchSupported(nfs),
        waterSlide = isWaterSlideSupported(nfs),
        customWaterOffset = CustomWater.offsetFor(model).takeIf { CustomWater.isSupported(featureSet) },
        fastRoute = isFastRouteSupported(nfs),
        routes = routeGates(model, featureSet, nfs),
        hasCarpetSettings = settings.hasCarpetSettings,
        hasFloorSettings = settings.hasFloorSettings,
        hasFloorPattern = settings.hasFloorPattern,
        hasDockSettings = settings.hasDockSettings,
        hasAutoEmptySettings = settings.hasAutoEmptySettings,
        hasObstacleSettings = settings.hasObstacleSettings,
        chargingMode = settings.chargingMode,
        adjustedBattery = settings.adjustedBattery,
        offlineMap = settings.offlineMap,
        customDnd = settings.customDnd,
        multiSlotDnd = settings.multiSlotDnd,
        voiceAssistant = settings.voiceAssistant,
        childLock = settings.childLock,
        matter = isMatterSupported(nfs),
        remoteControl = true, // official gate is apiLevel >= 10003, which every LocalRock robot meets
        pinNGo = true,
        cruiseHistory = secondary.cruiseHistory,
        firmwareUpdates = secondary.firmwareUpdates,
        autoFirmwareUpdates = secondary.autoFirmwareUpdates,
        dirtMap = secondary.dirtMap,
        dock = DockCapabilities(model, featureSet, nfs),
        mapTools = maps.mapTools,
        mapBackup = maps.mapBackup,
        maxRooms = maps.maxRooms,
        betaFeatures = betaFeatures,
        unlistedFeatures = unlisted,
        showsBetaFeatures = showsBetaPage(betaFeatures, unlisted),
        advertised = advertised,
    )
}
