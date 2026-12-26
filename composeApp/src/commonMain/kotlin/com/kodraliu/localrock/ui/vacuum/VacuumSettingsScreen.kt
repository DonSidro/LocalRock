package com.kodraliu.localrock.ui.vacuum

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kodraliu.localrock.shared.vacuum.AdvertisedFeature
import com.kodraliu.localrock.shared.vacuum.BetaFeatureState
import com.kodraliu.localrock.shared.vacuum.CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY
import com.kodraliu.localrock.shared.vacuum.CAMERA_BIT_OBSTACLE_PHOTOS
import com.kodraliu.localrock.shared.vacuum.CAMERA_BIT_PET_MODE
import com.kodraliu.localrock.shared.vacuum.CAMERA_BIT_PET_SNAPSHOT
import com.kodraliu.localrock.shared.vacuum.FeatureChoice
import com.kodraliu.localrock.shared.vacuum.choiceLabelFor
import com.kodraliu.localrock.shared.vacuum.CleanRecord
import com.kodraliu.localrock.shared.vacuum.CleanTimelineLabels
import com.kodraliu.localrock.shared.vacuum.CleanTimelineStep
import com.kodraliu.localrock.shared.vacuum.carpetModeChoices
import com.kodraliu.localrock.shared.vacuum.carpetModeOptions
import com.kodraliu.localrock.shared.vacuum.CleanSummary
import com.kodraliu.localrock.shared.vacuum.ObstaclePhotoData
import com.kodraliu.localrock.shared.vacuum.PatrolThumbnail
import com.kodraliu.localrock.shared.vacuum.map.MapObstacle
import com.kodraliu.localrock.shared.vacuum.map.isErasedMm
import com.kodraliu.localrock.shared.vacuum.ConsumableStatus
import com.kodraliu.localrock.shared.vacuum.totalAreaLabel
import com.kodraliu.localrock.shared.vacuum.finishReasonLabel
import com.kodraliu.localrock.shared.vacuum.cleanTypeLabel
import com.kodraliu.localrock.shared.vacuum.cleaningRecords
import com.kodraliu.localrock.shared.vacuum.cruiseRecords
import com.kodraliu.localrock.shared.vacuum.cruiseTitle
import com.kodraliu.localrock.shared.vacuum.isCruise
import com.kodraliu.localrock.shared.vacuum.cleanRecordTags
import com.kodraliu.localrock.shared.vacuum.cleanDurationLabel
import com.kodraliu.localrock.shared.vacuum.cleanAreaLabel
import com.kodraliu.localrock.shared.vacuum.DndSettings
import com.kodraliu.localrock.shared.vacuum.DockCapabilities
import com.kodraliu.localrock.shared.vacuum.FeatureSection
import com.kodraliu.localrock.shared.vacuum.inSection
import com.kodraliu.localrock.shared.vacuum.DockOptions
import com.kodraliu.localrock.shared.vacuum.DockSettings
import com.kodraliu.localrock.shared.vacuum.ValleySettings
import com.kodraliu.localrock.shared.vacuum.dryTimeLabel
import com.kodraliu.localrock.shared.vacuum.labelFor
import com.kodraliu.localrock.shared.vacuum.RobotSettings
import com.kodraliu.localrock.shared.vacuum.VolumeLevels
import com.kodraliu.localrock.shared.vacuum.volumeLabel
import com.kodraliu.localrock.shared.vacuum.volumeLevelIndex
import com.kodraliu.localrock.shared.vacuum.isDockedAndIdle
import com.kodraliu.localrock.shared.vacuum.washFrequencyLabel
import com.kodraliu.localrock.shared.vacuum.map.ParsedMap
import com.kodraliu.localrock.ui.AppColors
import com.kodraliu.localrock.ui.adaptive.CenteredContent
import com.kodraliu.localrock.ui.strings.VoiceStrings
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

// ── Navigation ────────────────────────────────────────────────────────────────

private sealed interface SettingsRoute {
    data object Root : SettingsRoute
    data object Maintenance : SettingsRoute
    data object DockSettings : SettingsRoute
    data object RobotSettings : SettingsRoute
    data object VoiceAssistant : SettingsRoute
    data object DndMode : SettingsRoute
    data object Carpet : SettingsRoute
    data object Floor : SettingsRoute
    data object Obstacle : SettingsRoute
    data object Valley : SettingsRoute
    data object BetaFeatures : SettingsRoute
    data object History : SettingsRoute
    data object Matter : SettingsRoute
    data object Firmware : SettingsRoute
}

/** Pages the new settings hub can open straight inside this screen until they get their own. */
enum class LegacySettingsPage { MAINTENANCE }

// ── Entry point ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun LegacyVacuumSettingsScreen(
    viewModel: VacuumViewModel,
    onBack: () -> Unit,
    startAt: LegacySettingsPage? = null,
) {
    val videoEnabled by viewModel.videoEnabled.collectAsState()
    val repository = viewModel.repository
    val mapRotation = 0 // the live map has no rotation setting yet (#81 adds it)
    var route by remember { mutableStateOf<SettingsRoute>(if (startAt == null) SettingsRoute.Root else SettingsRoute.Maintenance) }
    // Opened straight onto a page by the new settings hub, so back returns to it.
    val toRoot: () -> Unit = { if (startAt != null) onBack() else route = SettingsRoute.Root }
    // Sub-pages are local state, not nav destinations, so system back would leave Settings (#52).
    BackHandler(enabled = route != SettingsRoute.Root && startAt == null) {
        route = if (route == SettingsRoute.Valley) SettingsRoute.DockSettings else SettingsRoute.Root
    }
    val scope = rememberCoroutineScope()
    val consumables by repository.consumableStatus.collectAsState()
    val robotSettings by repository.robotSettings.collectAsState()
    val dockSettings by repository.dockSettings.collectAsState()
    val status by viewModel.status.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val dndSettings by repository.dndSettings.collectAsState()
    val valleySettings by repository.valleySettings.collectAsState()
    val cleanHistory by repository.cleanHistory.collectAsState()
    val cleanSummary by repository.cleanSummary.collectAsState()
    val rooms by repository.rooms.collectAsState()
    val firmwareUpdate by viewModel.firmwareUpdate.collectAsState()
    val betaFeatures by repository.betaFeatures.collectAsState()
    val betaFeaturesLoading by repository.betaFeaturesLoading.collectAsState()
    val betaFeatureDefs by viewModel.betaFeatureDefs.collectAsState()
    val unlistedFeatures by viewModel.unlistedFeatures.collectAsState()
    val showsBetaFeatures by viewModel.showsBetaFeatures.collectAsState()
    val supportsMatter by viewModel.supportsMatter.collectAsState()
    val dockCapabilities by viewModel.dockCapabilities.collectAsState()

    LaunchedEffect(Unit) {
        runCatching { repository.fetchRobotSettings() }
    }

    // Every feature the robot reports is read once, so a page with none is not offered. The list
    // grows when the robot's own flags arrive after the server's, and is read again then.
    LaunchedEffect(betaFeatureDefs) {
        if (repository.betaFeaturesNeedReading(betaFeatureDefs)) {
            runCatching { repository.fetchBetaFeatures(betaFeatureDefs) }
        }
    }

    when (route) {
        SettingsRoute.Root -> SettingsRootScreen(
            modelName = viewModel.modelName,
            firmwareVersion = viewModel.firmwareVersion,
            firmwareUpdate = firmwareUpdate,
            onCheckUpdate = { route = SettingsRoute.Firmware },
            onBack = onBack,
            onHistory = { route = SettingsRoute.History },
            onMaintenance = {
                scope.launch { runCatching { repository.fetchConsumableStatus() } }
                route = SettingsRoute.Maintenance
            },
            onCarpet = {
                scope.launch { runCatching { repository.fetchRobotSettings() } }
                route = SettingsRoute.Carpet
            },
            onFloor = if (betaFeatures.inSection(FeatureSection.FLOOR).isEmpty()) null else ({ route = SettingsRoute.Floor }),
            onObstacle = if (betaFeatures.inSection(FeatureSection.OBSTACLE).isEmpty() && robotSettings.cameraStatus == null) null else ({
                scope.launch { runCatching { repository.fetchRobotSettings() } }
                route = SettingsRoute.Obstacle
            }),
            onDockSettings = {
                scope.launch {
                    runCatching { repository.fetchDockSettings() }
                    runCatching { repository.fetchValleySettings() }
                }
                route = SettingsRoute.DockSettings
            },
            onRobotSettings = {
                scope.launch { runCatching { repository.fetchRobotSettings() } }
                route = SettingsRoute.RobotSettings
            },
            onDndMode = {
                scope.launch { runCatching { repository.fetchDndSettings() } }
                route = SettingsRoute.DndMode
            },
            onMatter = if (!supportsMatter) null else ({ route = SettingsRoute.Matter }),
            videoEnabled = videoEnabled,
            onVideoEnabled = viewModel::setVideoEnabled,
            onBetaFeatures = if (!showsBetaFeatures) null else ({
                route = SettingsRoute.BetaFeatures
            }),
        )
        SettingsRoute.Carpet -> CarpetScreen(
            settings = robotSettings,
            features = betaFeatures.inSection(FeatureSection.CARPET),
            onCarpetModeChange = { mode -> viewModel.report { it.setCarpetMode(mode) } },
            onToggle = { id, on -> viewModel.report { it.setBetaFeature(id, on) } },
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.Floor -> FeatureSectionScreen(
            title = "Floor cleaning",
            features = betaFeatures.inSection(FeatureSection.FLOOR),
            onToggle = { id, on -> viewModel.report { it.setBetaFeature(id, on) } },
            onChoice = { id, value -> viewModel.report { it.setBetaChoice(id, value) } },
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.Obstacle -> FeatureSectionScreen(
            title = "Obstacle avoidance",
            features = betaFeatures.inSection(FeatureSection.OBSTACLE),
            onToggle = { id, on -> viewModel.report { it.setBetaFeature(id, on) } },
            onChoice = { id, value -> viewModel.report { it.setBetaChoice(id, value) } },
            cameraStatus = robotSettings.cameraStatus,
            onTogglePetMode = { on -> viewModel.report { it.setPetModeEnabled(on) } },
            onToggleObstaclePhotos = { on, grantConsent ->
                viewModel.report { it.setObstaclePhotosEnabled(on, grantConsent) }
            },
            onTogglePetSnaps = { on -> viewModel.report { it.setPetSnapsEnabled(on) } },
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.BetaFeatures -> BetaFeaturesScreen(
            features = betaFeatures.inSection(FeatureSection.BETA),
            loading = betaFeaturesLoading,
            unlisted = unlistedFeatures,
            onToggle = { id, on -> viewModel.report { it.setBetaFeature(id, on) } },
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.Maintenance -> MaintenanceScreen(
            consumables = consumables,
            onRefresh = { scope.launch { runCatching { repository.fetchConsumableStatus() } } },
            onReset = { field -> scope.launch { runCatching { repository.resetConsumable(field) } } },
            onBack = toRoot,
        )
        SettingsRoute.DockSettings -> DockSettingsScreen(
            dockSettings = dockSettings,
            dockCapabilities = dockCapabilities,
            dockType = status.dockType,
            dockStatus = status.dockStatus,
            busy = busy,
            robotDockedAndIdle = status.isDockedAndIdle(),
            onWashModeChange = { mode -> viewModel.run { it.setWashMode(mode) } },
            onWashFrequencyChange = { mode, minutes -> viewModel.run { it.setWashFrequency(mode, minutes) } },
            onAutoEmptyModeChange = { mode -> viewModel.run { it.setAutoEmptyMode(mode) } },
            onEmptyWaterTank = { viewModel.run("Emptying the water tank") { it.emptyInbuiltWaterTank() } },
            features = betaFeatures.inSection(FeatureSection.DOCK),
            onFeatureToggle = { id, on -> viewModel.report { it.setBetaFeature(id, on) } },
            onFeatureChoice = { id, value -> viewModel.report { it.setBetaChoice(id, value) } },
            valleySettings = valleySettings,
            onMopDryingChange = { on -> viewModel.run { it.setMopDrying(on) } },
            onDryTimeChange = { seconds -> viewModel.run { it.setDryTime(seconds) } },
            onWashWaterTemperatureChange = { value -> viewModel.run { it.setWashWaterTemperature(value) } },
            onOpenValley = { route = SettingsRoute.Valley },
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.Valley -> ValleyScreen(
            valleySettings = valleySettings,
            onEnable = { sh, sm, eh, em -> viewModel.run { it.setValley(sh, sm, eh, em) } },
            onDisable = { viewModel.run { it.disableValley() } },
            onBack = { route = SettingsRoute.DockSettings },
        )
        SettingsRoute.RobotSettings -> RobotSettingsScreen(
            robotSettings = robotSettings,
            onFindRobot = { scope.launch { runCatching { repository.findMe() } } },
            onVolumeChange = { volume -> viewModel.report { it.setVolume(volume) } },
            onChildLockChange = { locked -> viewModel.report { it.setChildLock(locked) } },
            onLedChange = { on -> viewModel.report { it.setLed(on) } },
            features = betaFeatures.inSection(FeatureSection.ROBOT),
            onFeatureToggle = { id, on -> viewModel.report { it.setBetaFeature(id, on) } },
            onVoiceAssistant = if (viewModel.supportsVoiceAssistant.collectAsState().value) ({ route = SettingsRoute.VoiceAssistant }) else null,
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.VoiceAssistant -> VoiceAssistantSettings(viewModel, onBack = { route = SettingsRoute.RobotSettings })
        SettingsRoute.DndMode -> DndScreen(
            dndSettings = dndSettings,
            onEnable = { sh, sm, eh, em -> scope.launch { runCatching { repository.setDnd(sh, sm, eh, em) } } },
            onDisable = { scope.launch { runCatching { repository.disableDnd() } } },
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.Firmware -> FirmwareUpdateScreen(viewModel = viewModel, onBack = { route = SettingsRoute.Root })
        SettingsRoute.Matter -> MatterScreen(
            loadStatus = { repository.fetchMatterStatus() },
            requestKey = { repository.requestMatterKey() },
            reset = { repository.resetMatter() },
            onBack = { route = SettingsRoute.Root },
        )
        SettingsRoute.History -> {

            LaunchedEffect(Unit) {
                runCatching { repository.fetchCleanHistory() }
                runCatching { repository.fetchCleanSummary() }
            }
            HistoryScreen(
                records = cleanHistory,
                summary = cleanSummary,
                loadMap = { repository.fetchCleanRecordMap(it) },
                loadThumbnails = { task, x, y -> repository.fetchPatrolThumbnails(task, x, y) },
                loadObstaclePhoto = { repository.fetchObstaclePhoto(it) },
                loadPatrolOriginal = { task, x, y, photoId -> repository.fetchPatrolOriginal(task, x, y, photoId) },
                mapRotation = mapRotation,
                loadTimeline = repository::fetchCleanTimeline,
                roomName = { id -> rooms.firstOrNull { it.id == id }?.name },
                onRefresh = {
                    scope.launch {
                        runCatching { repository.fetchCleanHistory() }
                        runCatching { repository.fetchCleanSummary() }
                    }
                },
                onBack = { route = SettingsRoute.Root },
            )
        }
    }
}


@Composable
fun VacuumRemoteScreen(viewModel: VacuumViewModel, onBack: () -> Unit) {
    val repository = viewModel.repository
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { runCatching { repository.startRemoteControl() } }
    RemoteControlScreen(
        onMove = { v, o -> scope.launch { runCatching { repository.moveRemote(v, o, 1500) } } },
        onStop = { scope.launch { runCatching { repository.stopRemoteControl() } } },
        onBack = {
            scope.launch { runCatching { repository.stopRemoteControl() } }
            onBack()
        },
    )
}

@Composable
fun VacuumPinGoScreen(viewModel: VacuumViewModel, onBack: () -> Unit) {
    val parsedMap by viewModel.repository.parsedMap.collectAsState()
    val busy by viewModel.busy.collectAsState()
    PinGoScreen(
        parsedMap = parsedMap,
        busy = busy,
        // A refusal is shown by run(); onSent only fires once the robot has accepted the target.
        onGoto = { x, y, onSent ->
            viewModel.run {
                it.gotoTarget(x, y)
                onSent()
            }
        },
        onBack = onBack,
    )
}

@Composable
fun VacuumHistoryScreen(viewModel: VacuumViewModel, onBack: () -> Unit) {
    val repository = viewModel.repository
    val mapRotation = 0 // the live map has no rotation setting yet (#81 adds it)
    val scope = rememberCoroutineScope()
    val cleanHistory by repository.cleanHistory.collectAsState()
    val cleanSummary by repository.cleanSummary.collectAsState()
    val rooms by repository.rooms.collectAsState()
    LaunchedEffect(Unit) {
        runCatching { repository.fetchCleanHistory() }
        runCatching { repository.fetchCleanSummary() }
    }
    HistoryScreen(
        records = cleanHistory,
        summary = cleanSummary,
        loadMap = { repository.fetchCleanRecordMap(it) },
        loadThumbnails = { task, x, y -> repository.fetchPatrolThumbnails(task, x, y) },
        loadObstaclePhoto = { repository.fetchObstaclePhoto(it) },
        loadPatrolOriginal = { task, x, y, photoId -> repository.fetchPatrolOriginal(task, x, y, photoId) },
        mapRotation = mapRotation,
        loadTimeline = repository::fetchCleanTimeline,
        roomName = { id -> rooms.firstOrNull { it.id == id }?.name },
        onRefresh = {
            scope.launch {
                runCatching { repository.fetchCleanHistory() }
                runCatching { repository.fetchCleanSummary() }
            }
        },
        onBack = onBack,
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsRootScreen(
    modelName: String?,
    firmwareVersion: String?,
    firmwareUpdate: FirmwareUpdateState,
    onCheckUpdate: () -> Unit,
    onBack: () -> Unit,
    onHistory: () -> Unit,
    onMaintenance: () -> Unit,
    onCarpet: () -> Unit,
    onFloor: (() -> Unit)?,
    onObstacle: (() -> Unit)?,
    onDockSettings: () -> Unit,
    onRobotSettings: () -> Unit,
    onDndMode: () -> Unit,
    onMatter: (() -> Unit)?,
    videoEnabled: Boolean,
    onVideoEnabled: (Boolean) -> Unit,
    onBetaFeatures: (() -> Unit)?,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        CenteredContent {
            LazyColumn(contentPadding = padding) {
                item {
                    SettingsCategoryRow(
                        icon = Icons.Default.History,
                        iconTint = AppColors.AccentCyan,
                        title = "Cleaning history",
                        subtitle = "Past cleaning sessions and totals",
                        onClick = onHistory,
                    )
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingsCategoryRow(
                        icon = Icons.Default.Build,
                        iconTint = AppColors.Good,
                        title = "Maintenance",
                        subtitle = "Brush life and consumables",
                        onClick = onMaintenance,
                    )
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingsCategoryRow(
                        icon = Icons.Default.GridView,
                        iconTint = AppColors.Good,
                        title = "Carpet cleaning",
                        subtitle = "Carpet mode and deep cleaning",
                        onClick = onCarpet,
                    )
                }
                if (onFloor != null) {
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        SettingsCategoryRow(
                            icon = Icons.Default.CleaningServices,
                            iconTint = AppColors.AccentCyan,
                            title = "Floor cleaning",
                            subtitle = "Floor types, FlexiArm and pet areas",
                            onClick = onFloor,
                        )
                    }
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingsCategoryRow(
                        icon = Icons.Default.Home,
                        iconTint = AppColors.Water,
                        title = "Dock settings",
                        subtitle = "Auto-empty, wash and dry options",
                        onClick = onDockSettings,
                    )
                }
                if (onObstacle != null) {
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        SettingsCategoryRow(
                            icon = Icons.Default.Sensors,
                            iconTint = AppColors.AccentYellow,
                            title = "Obstacle avoidance",
                            subtitle = "Collision and object detection",
                            onClick = onObstacle,
                        )
                    }
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingsCategoryRow(
                        icon = Icons.Default.Settings,
                        iconTint = AppColors.AccentPurple,
                        title = "Robot settings",
                        subtitle = "Volume, child lock and more",
                        onClick = onRobotSettings,
                    )
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingsCategoryRow(
                        icon = Icons.Default.Schedule,
                        iconTint = AppColors.AccentIndigo,
                        title = "Do Not Disturb",
                        subtitle = "Set quiet hours for cleaning",
                        onClick = onDndMode,
                    )
                }
                if (onMatter != null) {
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        SettingsCategoryRow(
                            icon = Icons.Default.Link,
                            iconTint = AppColors.AccentIndigo,
                            title = "Matter",
                            subtitle = "Add the robot to Apple Home, Google Home and more",
                            onClick = onMatter,
                        )
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Experimental video", style = MaterialTheme.typography.titleMedium)
                            Text("Show video controls on supported robots. Requires server camera support and a reachable TURN endpoint.",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = videoEnabled, onCheckedChange = onVideoEnabled)
                    }
                }
                if (onBetaFeatures != null) {
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        SettingsCategoryRow(
                            icon = Icons.Default.Science,
                            iconTint = AppColors.AccentCyan,
                            title = "Beta features",
                            subtitle = "Other options your robot reports",
                            onClick = onBetaFeatures,
                        )
                    }
                }

                item {
                    Text(
                        "Firmware",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
                    )
                }
                item {
                    SettingRowInfo(
                        icon = Icons.Default.Router,
                        iconTint = AppColors.AccentIndigo,
                        title = "Model",
                        value = modelName ?: "Unknown",
                    )
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingRowInfo(
                        icon = Icons.Default.Memory,
                        iconTint = AppColors.AccentCyan,
                        title = "Firmware version",
                        value = firmwareVersion ?: "Unknown",
                    )
                }
                // The update check is hidden for now; FirmwareUpdateRow and the view model stay in place.
                if (SHOW_FIRMWARE_UPDATE_CHECK) {
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        FirmwareUpdateRow(state = firmwareUpdate, onCheck = onCheckUpdate)
                    }
                }
            }
        }
    }
}


private const val SHOW_FIRMWARE_UPDATE_CHECK = true

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DndScreen(
    dndSettings: DndSettings?,
    onEnable: (startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) -> Unit,
    onDisable: () -> Unit,
    onBack: () -> Unit,
) {
    val settings = dndSettings ?: DndSettings()
    var enabled by remember(dndSettings?.enabled) { mutableStateOf(settings.enabled) }
    var startHour by remember(dndSettings) { mutableStateOf(settings.startHour) }
    var startMinute by remember(dndSettings) { mutableStateOf(settings.startMinute) }
    var endHour by remember(dndSettings) { mutableStateOf(settings.endHour) }
    var endMinute by remember(dndSettings) { mutableStateOf(settings.endMinute) }

    fun formatTime(h: Int, m: Int) =
        "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    fun commit() = if (enabled) onEnable(startHour, startMinute, endHour, endMinute) else onDisable()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Do Not Disturb") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        CenteredContent {
            Column(
                modifier = Modifier.fillMaxWidth().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Enable quiet hours", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (enabled) "${formatTime(startHour, startMinute)} – ${formatTime(endHour, endMinute)}"
                            else "Robot will clean anytime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it; commit() },
                    )
                }

                if (enabled) {
                    HorizontalDivider()
                    Text("Start time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        NumberStepper2(label = "Hour", value = startHour, range = 0..23, onValueChange = { startHour = it; commit() })
                        Text(":", style = MaterialTheme.typography.headlineMedium)
                        NumberStepper2(label = "Minute", value = startMinute, range = 0..59, step = 15, onValueChange = { startMinute = it; commit() })
                    }

                    Text("End time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        NumberStepper2(label = "Hour", value = endHour, range = 0..23, onValueChange = { endHour = it; commit() })
                        Text(":", style = MaterialTheme.typography.headlineMedium)
                        NumberStepper2(label = "Minute", value = endMinute, range = 0..59, step = 15, onValueChange = { endMinute = it; commit() })
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            "Robot won't start cleaning between ${formatTime(startHour, startMinute)} and ${formatTime(endHour, endMinute)}.",
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberStepper2(label: String, value: Int, range: IntRange, step: Int = 1, onValueChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { val next = value - step; onValueChange(if (next < range.first) range.last - (range.last % step) else next) },
                    modifier = Modifier.size(40.dp),
                ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, Modifier.size(20.dp)) }
                Text(value.toString().padStart(2, '0'), style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(42.dp), textAlign = TextAlign.Center)
                IconButton(
                    onClick = { val next = value + step; onValueChange(if (next > range.last) range.first else next) },
                    modifier = Modifier.size(40.dp),
                ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconTint.copy(alpha = 0.12f),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(22.dp), iconTint)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaintenanceScreen(
    consumables: ConsumableStatus?,
    onRefresh: () -> Unit,
    onReset: (String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Maintenance") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Refresh") }
                },
            )
        },
    ) { padding ->
        CenteredContent {
            if (consumables == null) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            Icons.Default.Build,
                            null,
                            Modifier.size(48.dp),
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("Could not load consumable data", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = onRefresh) { Text("Retry") }
                    }
                }
            } else {
                LazyColumn(contentPadding = padding) {
                    item {
                        val used = consumables.mainBrushWorkTime ?: 0L
                        ConsumableItem(
                            icon = Icons.Default.Cached,
                            iconTint = AppColors.Good,
                            title = "Main Brush",
                            percent = ConsumableStatus.percentLeft(used, ConsumableStatus.MAIN_BRUSH_LIFETIME_S),
                            detail = hoursLeft(used, ConsumableStatus.MAIN_BRUSH_LIFETIME_S),
                            onReset = { onReset("main_brush_work_time") },
                        )
                    }
                    item { HorizontalDivider(Modifier.padding(start = 76.dp)) }
                    item {
                        val used = consumables.sideBrushWorkTime ?: 0L
                        ConsumableItem(
                            icon = Icons.Default.Autorenew,
                            iconTint = AppColors.Water,
                            title = "Side Brush",
                            percent = ConsumableStatus.percentLeft(used, ConsumableStatus.SIDE_BRUSH_LIFETIME_S),
                            detail = hoursLeft(used, ConsumableStatus.SIDE_BRUSH_LIFETIME_S),
                            onReset = { onReset("side_brush_work_time") },
                        )
                    }
                    item { HorizontalDivider(Modifier.padding(start = 76.dp)) }
                    item {
                        val used = consumables.filterWorkTime ?: 0L
                        ConsumableItem(
                            icon = Icons.Default.Air,
                            iconTint = AppColors.AccentPurple,
                            title = "Filter",
                            percent = ConsumableStatus.percentLeft(used, ConsumableStatus.FILTER_LIFETIME_S),
                            detail = hoursLeft(used, ConsumableStatus.FILTER_LIFETIME_S),
                            onReset = { onReset("filter_work_time") },
                        )
                    }
                    item { HorizontalDivider(Modifier.padding(start = 76.dp)) }
                    item {
                        val percent = ConsumableStatus.percentLeft(
                            consumables.sensorDirtyTime ?: 0L,
                            ConsumableStatus.SENSOR_LIFETIME_S,
                        )
                        ConsumableItem(
                            icon = Icons.Default.Sensors,
                            iconTint = AppColors.Warn,
                            title = "Sensors",
                            percent = percent,
                            detail = cleanState(percent),
                            showPercent = false,
                            onReset = { onReset("sensor_dirty_time") },
                        )
                    }
                    item { HorizontalDivider(Modifier.padding(start = 76.dp)) }
                    item {
                        ConsumableItem(
                            icon = Icons.Default.Build,
                            iconTint = AppColors.AccentCyan,
                            title = "Mop",
                            detail = "Replace as needed.",
                        )
                    }
                    consumables.strainerWorkTime?.let { used ->
                        item { HorizontalDivider(Modifier.padding(start = 76.dp)) }
                        item {
                            val percent = ConsumableStatus.percentLeft(used, ConsumableStatus.STRAINER_LIFETIME_RUNS)
                            ConsumableItem(
                                icon = Icons.Default.FilterAlt,
                                iconTint = AppColors.AccentIndigo,
                                title = "Cleaning Tray",
                                percent = percent,
                                detail = cleanState(percent),
                                showPercent = false,
                                onReset = { onReset("strainer_work_times") },
                            )
                        }
                    }
                    consumables.cleaningBrushWorkTime?.let { used ->
                        item { HorizontalDivider(Modifier.padding(start = 76.dp)) }
                        item {
                            val percent = ConsumableStatus.percentLeft(used, ConsumableStatus.CLEANING_BRUSH_LIFETIME_RUNS)
                            ConsumableItem(
                                icon = Icons.Default.CleaningServices,
                                iconTint = AppColors.AccentCyan,
                                title = "Maintenance Brush",
                                percent = percent,
                                detail = cleanState(percent),
                                showPercent = false,
                                onReset = { onReset("cleaning_brush_work_times") },
                            )
                        }
                    }
                    item { HorizontalDivider(Modifier.padding(start = 76.dp)) }
                    item {
                        ConsumableItem(
                            icon = Icons.Default.Delete,
                            iconTint = AppColors.AccentCyan,
                            title = "Dust Bag",
                            detail = "Replace as needed.",
                        )
                    }
                }
            }
        }
    }
}

private fun hoursLeft(usedSeconds: Long, maxSeconds: Long): String {
    val remaining = (maxSeconds - usedSeconds).coerceAtLeast(0L)
    val hours = remaining / 3600L
    val minutes = (remaining % 3600L) / 60L
    return if (hours > 0) "${hours}h ${minutes}m remaining" else "${minutes}m remaining"
}

private fun cleanState(percent: Int): String = when {
    percent <= 0 -> "Must clean"
    percent <= 20 -> "Clean soon"
    else -> "Normal"
}

@Composable
private fun ConsumableItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    detail: String,
    percent: Int? = null,
    showPercent: Boolean = true,
    onReset: (() -> Unit)? = null,
) {
    val progressColor = when {
        percent == null -> MaterialTheme.colorScheme.onSurfaceVariant
        percent > 20 -> AppColors.Good
        percent > 5 -> AppColors.Warn
        else -> MaterialTheme.colorScheme.error
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = iconTint.copy(alpha = 0.12f),
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(22.dp), iconTint)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (percent != null && showPercent) {
                    Text("$percent%", style = MaterialTheme.typography.labelMedium, color = progressColor, fontWeight = FontWeight.Bold)
                }
            }
            if (percent != null) {
                LinearProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = progressColor,
                    trackColor = if (percent <= 0) progressColor else MaterialTheme.colorScheme.surfaceVariant,
                )
            }
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (percent != null && percent <= 0 && !showPercent) progressColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onReset != null) {
            TextButton(onClick = onReset, modifier = Modifier.padding(top = 4.dp)) {
                Text("Reset", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryScreen(
    records: List<CleanRecord>,
    summary: CleanSummary?,
    loadMap: suspend (beginEpoch: Long) -> ParsedMap,
    loadThumbnails: suspend (taskId: Long, x: Int, y: Int) -> List<PatrolThumbnail>,
    loadObstaclePhoto: suspend (String) -> ObstaclePhotoData,
    loadPatrolOriginal: suspend (taskId: Long, x: Int, y: Int, photoId: String) -> ByteArray,
    mapRotation: Int,
    loadTimeline: suspend (CleanRecord) -> List<CleanTimelineStep>?,
    roomName: (Int) -> String?,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    var selected by remember { mutableStateOf<CleanRecord?>(null) }
    var cruiseTab by remember { mutableStateOf(false) }
    val open = selected
    val hasCruise = (summary?.patrolCount ?: 0) > 0 || records.any { it.isCruise }
    val showCruise = hasCruise && cruiseTab
    val shown = when {
        !hasCruise -> records.sortedByDescending { it.beginEpoch }
        showCruise -> records.cruiseRecords()
        else -> records.cleaningRecords().sortedByDescending { it.beginEpoch }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (open == null) "History" else formatCleanRecordTime(open.beginEpoch)) },
                navigationIcon = {
                    IconButton(onClick = { if (open == null) onBack() else selected = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    if (open == null) {
                        IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Refresh") }
                    }
                },
            )
        },
    ) { padding ->
        CenteredContent {
            if (open != null) {
                if (open.isCruise) {
                    CruiseRecordDetail(open, loadMap, loadThumbnails, loadPatrolOriginal, mapRotation, Modifier.padding(padding))
                } else {
                    CleanRecordDetail(open, loadMap, loadObstaclePhoto, loadTimeline, roomName, mapRotation, Modifier.padding(padding))
                }
            } else if (records.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(Icons.Default.History, null, Modifier.size(48.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("No history yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Complete a cleaning session to see it here",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(onClick = onRefresh) { Text("Load history") }
                    }
                }
            } else {
                LazyColumn(contentPadding = padding) {
                    if (summary != null) {
                        item { CleanSummaryCard(summary) }
                    }
                    if (hasCruise) {
                        item {
                            TabRow(selectedTabIndex = if (showCruise) 1 else 0) {
                                Tab(selected = !showCruise, onClick = { cruiseTab = false }, text = { Text("Cleaning") })
                                Tab(selected = showCruise, onClick = { cruiseTab = true }, text = { Text("Cruise") })
                            }
                        }
                    }
                    if (showCruise && shown.isEmpty()) {
                        item {
                            Text(
                                "No cruise runs on the robot",
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(shown, key = { it.beginEpoch }) { record ->
                        if (record.isCruise) {
                            CruiseRecordRow(record, onClick = { selected = record })
                        } else {
                            CleanRecordRow(record, onClick = { selected = record })
                        }
                        HorizontalDivider(Modifier.padding(start = 72.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanSummaryCard(summary: CleanSummary) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            SummaryStatItem(totalAreaLabel(summary.totalAreaMm2), "Total Area")
            SummaryStatItem("${summary.totalTimeSec / 3600} h", "Total Time")
            SummaryStatItem("${summary.totalCount}", "Working Times")
        }
    }
}

@Composable
private fun SummaryStatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CleanRecordRow(record: CleanRecord, onClick: () -> Unit) {
    val done = record.complete == 1
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (done) Icons.Default.CheckCircle else Icons.Default.Warning,
                    null,
                    Modifier.size(22.dp),
                    if (done) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                formatCleanRecordTime(record.beginEpoch),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                listOfNotNull(
                    cleanTypeLabel(record.cleanType),
                    cleanDurationLabel(record.durationSeconds),
                    cleanAreaLabel(record.shownAreaMm2),
                ).joinToString("  |  "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CruiseRecordRow(record: CleanRecord, onClick: () -> Unit) {
    val done = record.complete == 1
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (done) Icons.Default.CheckCircle else Icons.Default.Warning,
                    null,
                    Modifier.size(22.dp),
                    if (done) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "${record.cruiseTitle}, ${cleanDurationLabel(record.durationSeconds)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                formatCleanRecordTime(record.beginEpoch),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CleanRecordDetail(
    record: CleanRecord,
    loadMap: suspend (beginEpoch: Long) -> ParsedMap,
    loadObstaclePhoto: suspend (String) -> ObstaclePhotoData,
    loadTimeline: suspend (CleanRecord) -> List<CleanTimelineStep>?,
    roomName: (Int) -> String?,
    mapRotation: Int,
    modifier: Modifier = Modifier,
) {
    val done = record.complete == 1
    val tags = cleanRecordTags(record)
    var map by remember(record.beginEpoch) { mutableStateOf<ParsedMap?>(null) }
    var failed by remember(record.beginEpoch) { mutableStateOf(false) }
    var openObstacle by remember(record.beginEpoch) { mutableStateOf<MapObstacle?>(null) }
    LaunchedEffect(record.beginEpoch) {
        runCatching { loadMap(record.beginEpoch) }.onSuccess { map = it }.onFailure { failed = true }
    }
    val visibleObstacles = remember(map) {
        map?.let { m -> m.obstacles.filter { !m.isErasedMm(it.x, it.y) } }.orEmpty()
    }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            when {
                map != null -> SavedMapImage(
                    map = map!!,
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    rotationDegrees = mapRotation,
                    showObstacles = true,
                    onObstacleTap = { openObstacle = it },
                )
                failed -> Text("Couldn't load this run's map", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
        if (visibleObstacles.isNotEmpty()) {
            Text(
                "${visibleObstacles.size} obstacle${if (visibleObstacles.size == 1) "" else "s"} marked — tap a badge on the map to inspect",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (done) Icons.Default.CheckCircle else Icons.Default.Warning,
                        null,
                        Modifier.size(24.dp),
                        if (done) AppColors.Good else AppColors.Warn,
                    )
                    Text(finishReasonLabel(record), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                if (tags.isNotEmpty()) {
                    Text(
                        tags.joinToString(" | "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                SummaryStatItem(cleanDurationLabel(record.durationSeconds), "Cleaning Time")
                SummaryStatItem(cleanAreaLabel(record.shownAreaMm2), "Cleaning Area")
            }
        }
        CleanTimelineCard(record, loadTimeline, roomName)
    }
    openObstacle?.let { obstacle ->
        ModalBottomSheet(onDismissRequest = { openObstacle = null }) {
            ObstacleSheetContent(obstacle, loadPhoto = loadObstaclePhoto)
        }
    }
}

@Composable
private fun CleanTimelineCard(
    record: CleanRecord,
    loadTimeline: suspend (CleanRecord) -> List<CleanTimelineStep>?,
    roomName: (Int) -> String?,
) {
    var loading by remember(record.beginEpoch) { mutableStateOf(true) }
    var steps by remember(record.beginEpoch) { mutableStateOf<List<CleanTimelineStep>?>(null) }
    LaunchedEffect(record.beginEpoch) {
        steps = runCatching { loadTimeline(record) }.getOrNull()
        loading = false
    }
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.extraLarge) {
        CleanTimelineSection(steps, record.beginEpoch, loading, roomName)
    }
}

@Composable
private fun CleanTimelineSection(steps: List<CleanTimelineStep>?, beginEpoch: Long, loading: Boolean, roomName: (Int) -> String?) {
    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        when {
            loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            steps == null -> Text(
                "No timeline for this run",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> steps.forEach { step ->
                val isError = step is CleanTimelineStep.Error
                Row(Modifier.padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        timelineOffset(step.time - beginEpoch),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(56.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            CleanTimelineLabels.title(step, roomName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                        CleanTimelineLabels.detail(step)?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DockSettingsScreen(
    dockSettings: DockSettings,
    dockCapabilities: DockCapabilities,
    dockType: Int?,
    dockStatus: Int?,
    busy: Boolean,
    robotDockedAndIdle: Boolean,
    onWashModeChange: (Int) -> Unit,
    onWashFrequencyChange: (Int, Int?) -> Unit,
    onAutoEmptyModeChange: (Int) -> Unit,
    onEmptyWaterTank: () -> Unit,
    features: List<BetaFeatureState>,
    onFeatureToggle: (String, Boolean) -> Unit,
    onFeatureChoice: (String, Int) -> Unit,
    valleySettings: ValleySettings?,
    onMopDryingChange: (Boolean) -> Unit,
    onDryTimeChange: (Int) -> Unit,
    onWashWaterTemperatureChange: (Int) -> Unit,
    onOpenValley: () -> Unit,
    onBack: () -> Unit,
) {
    var dialogTarget by remember { mutableStateOf<String?>(null) }
    var confirmEmptyTank by remember { mutableStateOf(false) }

    val washFrequencyOptions = dockCapabilities.washFrequencyOptions
    val dryTimeOptions = dockCapabilities.dryTimeOptions(dockSettings.dryTimeSeconds)
    val smartWash = dockSettings.smartWash
    val washFrequencyIndex = washFrequencyOptions.indexOfFirst {
        smartWash != null && it.mode == smartWash.mode && (it.mode != 0 || it.intervalMinutes?.times(60) == smartWash.intervalSeconds)
    }
    val washModes = dockCapabilities.washModes(dockType, dockStatus)
    val washModeIndex = washModes.indexOfFirst { it.first == dockCapabilities.washModeCode(dockSettings.washMode, dockType) }
    val autoEmptyModes = dockCapabilities.autoEmptyModes
    val dockKnown = dockType != null && dockType != 0
    val washFrequencyEnabled = !busy && dockKnown && smartWash != null && washFrequencyOptions.isNotEmpty()
    val washModeEnabled = !busy && dockKnown && dockSettings.washMode != null && washModes.isNotEmpty()
    val autoEmptyEnabled = !busy && dockSettings.autoEmptyMode != null && autoEmptyModes.isNotEmpty()
    val emptyWaterTankEnabled = !busy && robotDockedAndIdle

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dock Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        CenteredContent {
            LazyColumn(contentPadding = padding) {
                item {
                    SettingRowClickable(
                        icon = Icons.Default.WaterDrop,
                        iconTint = AppColors.Water,
                        title = "Mop wash frequency",
                        subtitle = washFrequencyLabel(smartWash),
                        enabled = washFrequencyEnabled,
                        onClick = { dialogTarget = "wash_freq" },
                    )
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingRowClickable(
                        icon = Icons.Default.WaterDrop,
                        iconTint = AppColors.AccentCyan,
                        title = "Washing mode",
                        subtitle = dockCapabilities.washModeLabel(dockSettings.washMode, dockType),
                        enabled = washModeEnabled,
                        onClick = { dialogTarget = "wash_mode" },
                    )
                }
                dockSettings.washWaterTemperature?.let { temperature ->
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        SettingRowClickable(
                            icon = Icons.Default.Thermostat,
                            iconTint = AppColors.Warn,
                            title = "Washing water temperature",
                            subtitle = DockOptions.washWaterTemperature(dockType).labelFor(temperature),
                            enabled = !busy,
                            onClick = { dialogTarget = "wash_temp" },
                        )
                    }
                }
                dockSettings.mopDrying?.let { drying ->
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        SettingRowSwitch(
                            icon = Icons.Default.Air,
                            iconTint = AppColors.AccentCyan,
                            title = "Mop drying",
                            subtitle = if (drying) "Dries the mops on the dock after cleaning" else "Mops are left wet on the dock",
                            checked = drying,
                            enabled = !busy,
                            onCheckedChange = onMopDryingChange,
                        )
                    }
                    dockSettings.dryTimeSeconds?.let { seconds ->
                        item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                        item {
                            SettingRowClickable(
                                icon = Icons.Default.Schedule,
                                iconTint = AppColors.AccentCyan,
                                title = "Drying time",
                                subtitle = dryTimeLabel(seconds),
                                enabled = !busy,
                                onClick = { dialogTarget = "dry_time" },
                            )
                        }
                    }
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingRowClickable(
                        icon = Icons.Default.Delete,
                        iconTint = AppColors.Good,
                        title = "Auto-empty mode",
                        subtitle = dockCapabilities.autoEmptyModeLabel(dockSettings.autoEmptyMode),
                        enabled = autoEmptyEnabled,
                        onClick = { dialogTarget = "auto_empty" },
                    )
                }
                valleySettings?.let { valley ->
                    item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                    item {
                        SettingRowClickable(
                            icon = Icons.Default.Schedule,
                            iconTint = AppColors.Good,
                            title = "Off-peak electricity",
                            subtitle = if (valley.enabled) "${clockText(valley.startHour, valley.startMinute)} to ${clockText(valley.endHour, valley.endMinute)}" else "Off",
                            enabled = !busy,
                            onClick = onOpenValley,
                        )
                    }
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingRowClickable(
                        icon = Icons.Default.WaterDrop,
                        iconTint = AppColors.Water,
                        title = "Internal water tank",
                        subtitle = "Empty through the dock",
                        enabled = emptyWaterTankEnabled,
                        onClick = { confirmEmptyTank = true },
                    )
                }
                items(features, key = { it.def.id }) { f ->
                    HorizontalDivider(Modifier.padding(start = 72.dp))
                    FeatureToggleRow(f, onFeatureToggle, onFeatureChoice)
                }
            }
        }
    }

    if (confirmEmptyTank) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTank = false },
            title = { Text("Empty the water tank?") },
            text = { Text("Remove both mop holders with their pads, then place the robot back in the dock before starting.") },
            confirmButton = {
                TextButton(
                    enabled = emptyWaterTankEnabled,
                    onClick = { confirmEmptyTank = false; onEmptyWaterTank() },
                ) { Text("Mops removed, start") }
            },
            dismissButton = { TextButton(onClick = { confirmEmptyTank = false }) { Text("Cancel") } },
        )
    }

    when (dialogTarget) {
        "wash_freq" -> SimplePickerDialog(
            title = "Mop wash frequency",
            options = washFrequencyOptions.map { it.label },
            selected = washFrequencyIndex,
            onSelect = {
                val option = washFrequencyOptions[it]
                onWashFrequencyChange(option.mode, option.intervalMinutes)
                dialogTarget = null
            },
            enabled = washFrequencyEnabled,
            onDismiss = { dialogTarget = null },
        )
        "wash_mode" -> SimplePickerDialog(
            title = "Washing mode",
            options = washModes.map { it.second },
            selected = washModeIndex,
            onSelect = { onWashModeChange(washModes[it].first); dialogTarget = null },
            enabled = washModeEnabled,
            onDismiss = { dialogTarget = null },
        )
        "wash_temp" -> SimplePickerDialog(
            title = "Washing water temperature",
            options = DockOptions.washWaterTemperature(dockType).map { it.label },
            selected = DockOptions.washWaterTemperature(dockType).indexOfFirst { it.code == dockSettings.washWaterTemperature },
            onSelect = { onWashWaterTemperatureChange(DockOptions.washWaterTemperature(dockType)[it].code); dialogTarget = null },
            enabled = !busy,
            onDismiss = { dialogTarget = null },
        )
        "dry_time" -> SimplePickerDialog(
            title = "Drying time",
            options = dryTimeOptions.map { it.label },
            selected = dryTimeOptions.indexOfFirst { it.code == dockSettings.dryTimeSeconds },
            onSelect = { onDryTimeChange(dryTimeOptions[it].code); dialogTarget = null },
            enabled = !busy,
            onDismiss = { dialogTarget = null },
        )
        "auto_empty" -> SimplePickerDialog(
            title = "Auto-empty mode",
            options = autoEmptyModes.map { it.second },
            selected = autoEmptyModes.indexOfFirst { it.first == dockSettings.autoEmptyMode },
            onSelect = { onAutoEmptyModeChange(autoEmptyModes[it].first); dialogTarget = null },
            enabled = autoEmptyEnabled,
            onDismiss = { dialogTarget = null },
        )
    }
}

private fun clockText(hour: Int, minute: Int) = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ValleyScreen(
    valleySettings: ValleySettings?,
    onEnable: (startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) -> Unit,
    onDisable: () -> Unit,
    onBack: () -> Unit,
) {
    val settings = valleySettings ?: ValleySettings()
    var enabled by remember(valleySettings?.enabled) { mutableStateOf(settings.enabled) }
    var startHour by remember(valleySettings) { mutableStateOf(settings.startHour) }
    var startMinute by remember(valleySettings) { mutableStateOf(settings.startMinute) }
    var endHour by remember(valleySettings) { mutableStateOf(settings.endHour) }
    var endMinute by remember(valleySettings) { mutableStateOf(settings.endMinute) }

    fun commit() = if (enabled) onEnable(startHour, startMinute, endHour, endMinute) else onDisable()

    // Each tap on a stepper changes a time, so the robot is written once they stop, not on every tap.
    var timesTouched by remember { mutableStateOf(false) }
    LaunchedEffect(startHour, startMinute, endHour, endMinute) {
        if (!timesTouched) return@LaunchedEffect
        kotlinx.coroutines.delay(800)
        commit()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Off-peak electricity") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        CenteredContent {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Limit charging and drying to off-peak hours", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (enabled) "${clockText(startHour, startMinute)} to ${clockText(endHour, endMinute)}" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it; commit() })
                }
                if (enabled) {
                    HorizontalDivider()
                    Text("Start time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ClockStepper(startHour, startMinute, onHourChange = { startHour = it; timesTouched = true }, onMinuteChange = { startMinute = it; timesTouched = true })
                    Text("End time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ClockStepper(endHour, endMinute, onHourChange = { endHour = it; timesTouched = true }, onMinuteChange = { endMinute = it; timesTouched = true })
                }
            }
        }
    }
}

@Composable
internal fun SimplePickerDialog(
    title: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = index == selected, enabled = enabled, onClick = { onSelect(index) })
                        Spacer(Modifier.width(8.dp))
                        Text(option, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RobotSettingsScreen(
    robotSettings: RobotSettings,
    onFindRobot: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onChildLockChange: (Boolean) -> Unit,
    onLedChange: (Boolean) -> Unit,
    features: List<BetaFeatureState>,
    onFeatureToggle: (String, Boolean) -> Unit,
    onVoiceAssistant: (() -> Unit)? = null,
    onBack: () -> Unit,
) {
    var findTriggered by remember { mutableStateOf(false) }
    var showVolumeDialog by remember { mutableStateOf(false) }

    val volumeLabel = volumeLabel(robotSettings.volume)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Robot Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        CenteredContent {
            LazyColumn(contentPadding = padding) {
                item {
                    SettingRowClickable(
                        icon = Icons.Default.Sensors,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Find Robot",
                        subtitle = if (findTriggered) "Beeping…" else "Make the robot beep to locate it",
                        onClick = { onFindRobot(); findTriggered = true },
                    )
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    // Voice control robots keep the volume on the Voice Assistant page, as the official app does.
                    if (onVoiceAssistant != null) {
                        SettingRowClickable(
                            icon = Icons.Default.RecordVoiceOver,
                            iconTint = AppColors.Water,
                            title = VoiceStrings.VOICE_ASSISTANT,
                            subtitle = VoiceStrings.VOICE_ASSISTANT_ENTRY,
                            onClick = onVoiceAssistant,
                        )
                    } else {
                        SettingRowClickable(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            iconTint = AppColors.Water,
                            title = "Volume",
                            subtitle = volumeLabel,
                            onClick = { showVolumeDialog = true },
                        )
                    }
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingRowSwitch(
                        icon = Icons.Default.Lock,
                        iconTint = AppColors.Warn,
                        title = "Child Lock",
                        subtitle = if (robotSettings.childLock) "Buttons locked on robot" else "Buttons active on robot",
                        checked = robotSettings.childLock,
                        onCheckedChange = onChildLockChange,
                    )
                }
                item { HorizontalDivider(Modifier.padding(start = 72.dp)) }
                item {
                    SettingRowSwitch(
                        icon = Icons.Default.Lightbulb,
                        iconTint = AppColors.AccentYellow,
                        title = "Status LED",
                        subtitle = if (robotSettings.ledEnabled) "LED indicator on" else "LED indicator off",
                        checked = robotSettings.ledEnabled,
                        onCheckedChange = onLedChange,
                    )
                }
                items(features, key = { it.def.id }) { f ->
                    HorizontalDivider(Modifier.padding(start = 72.dp))
                    FeatureToggleRow(f, onFeatureToggle)
                }
            }
        }
    }

    if (showVolumeDialog) {
        SimplePickerDialog(
            title = "Volume",
            options = VolumeLevels.map { it.second },
            selected = volumeLevelIndex(robotSettings.volume),
            onSelect = { onVolumeChange(VolumeLevels[it].first); showVolumeDialog = false },
            onDismiss = { showVolumeDialog = false },
        )
    }
}

/** One feature the robot reports, as a switch under the page it belongs to. */
@Composable
private fun FeatureToggleRow(
    f: BetaFeatureState,
    onToggle: (String, Boolean) -> Unit,
    onChoice: (String, Int) -> Unit = { _, _ -> },
) {
    val icon = when (f.def.section) {
        FeatureSection.CARPET -> Icons.Default.GridView
        FeatureSection.FLOOR -> Icons.Default.CleaningServices
        FeatureSection.OBSTACLE -> Icons.Default.Sensors
        FeatureSection.DOCK -> Icons.Default.Home
        FeatureSection.ROBOT -> Icons.Default.Settings
        FeatureSection.BETA -> Icons.Default.Science
    }
    val choices = f.def.choices
    if (choices != null) {
        var showPicker by remember { mutableStateOf(false) }
        SettingRowClickable(
            icon = icon,
            iconTint = AppColors.AccentCyan,
            title = f.def.title,
            subtitle = f.choiceLabel ?: f.def.description,
            onClick = { showPicker = true },
        )
        if (showPicker) {
            ChoicePickerDialog(
                title = f.def.title,
                choices = choices,
                selected = f.value,
                onSelect = { onChoice(f.def.id, it); showPicker = false },
                onDismiss = { showPicker = false },
            )
        }
        return
    }
    SettingRowSwitch(
        icon = icon,
        iconTint = AppColors.AccentCyan,
        title = f.def.title,
        subtitle = f.def.description,
        checked = f.enabled,
        onCheckedChange = { onToggle(f.def.id, it) },
    )
}

/** Radio list of a multi-choice setting's values; a current value with no listed choice shows as an extra "Other (n)" line. */
@Composable
private fun ChoicePickerDialog(
    title: String,
    choices: List<FeatureChoice>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val unknown = selected?.takeIf { v -> choices.none { it.value == v } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                choices.forEach { choice ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = choice.value == selected, onClick = { if (choice.value != selected) onSelect(choice.value) })
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(choice.label, style = MaterialTheme.typography.bodyMedium)
                            choice.description?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (unknown != null) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = true, enabled = false, onClick = {})
                        Spacer(Modifier.width(8.dp))
                        Text(choiceLabelFor(choices, unknown), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeatureSectionScreen(
    title: String,
    features: List<BetaFeatureState>,
    onToggle: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    onChoice: (String, Int) -> Unit = { _, _ -> },
    cameraStatus: Int? = null,
    onTogglePetMode: ((Boolean) -> Unit)? = null,
    onToggleObstaclePhotos: ((enabled: Boolean, grantPrivacyConsent: Boolean) -> Unit)? = null,
    onTogglePetSnaps: ((Boolean) -> Unit)? = null,
) {
    var confirmObstaclePhotoConsent by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        CenteredContent {
            LazyColumn(contentPadding = padding) {
                if (cameraStatus != null && onTogglePetMode != null && onToggleObstaclePhotos != null && onTogglePetSnaps != null) {
                    val petModeOn = (cameraStatus and CAMERA_BIT_PET_MODE) != 0
                    val obstaclePhotosOn = (cameraStatus and CAMERA_BIT_OBSTACLE_PHOTOS) != 0
                    val obstaclePhotoPrivacyAgreed = (cameraStatus and CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY) != 0
                    val petSnapsOn = (cameraStatus and CAMERA_BIT_PET_SNAPSHOT) != 0
                    val petSnapsAllowed = petModeOn && obstaclePhotosOn
                    item(key = "camera_pet_mode") {
                        ListItem(
                            headlineContent = { Text("Pet mode (I have pets)") },
                            supportingContent = { Text("Enable pet recognition and Find my pet") },
                            trailingContent = {
                                Switch(
                                    checked = petModeOn,
                                    onCheckedChange = onTogglePetMode,
                                )
                            },
                        )
                        HorizontalDivider(Modifier.padding(start = 16.dp))
                    }
                    item(key = "camera_obstacle_photos") {
                        ListItem(
                            headlineContent = { Text("Obstacle photos") },
                            supportingContent = { Text("Save encrypted photos of obstacles spotted during cleaning") },
                            trailingContent = {
                                Switch(
                                    checked = obstaclePhotosOn,
                                    onCheckedChange = { on ->
                                        if (on && !obstaclePhotoPrivacyAgreed) {
                                            confirmObstaclePhotoConsent = true
                                        } else {
                                            onToggleObstaclePhotos(on, false)
                                        }
                                    },
                                )
                            },
                        )
                        HorizontalDivider(Modifier.padding(start = 16.dp))
                    }
                    item(key = "camera_pet_snaps") {
                        ListItem(
                            headlineContent = { Text("Pet snaps") },
                            supportingContent = {
                                Text(
                                    if (petSnapsAllowed) "Save encrypted photos of pets during cleaning and Find my pet"
                                    else "Enable Pet mode and Obstacle photos first"
                                )
                            },
                            trailingContent = {
                                Switch(
                                    checked = petSnapsOn,
                                    enabled = petSnapsAllowed,
                                    onCheckedChange = onTogglePetSnaps,
                                )
                            },
                        )
                        HorizontalDivider(Modifier.padding(start = 16.dp))
                    }
                }
                items(features, key = { it.def.id }) { f ->
                    FeatureToggleRow(f, onToggle, onChoice)
                    HorizontalDivider(Modifier.padding(start = 72.dp))
                }
            }
        }
    }
    if (confirmObstaclePhotoConsent && onToggleObstaclePhotos != null) {
        AlertDialog(
            onDismissRequest = { confirmObstaclePhotoConsent = false },
            title = { Text("Allow obstacle photos?") },
            text = {
                Text(
                    "Turning on Obstacle photos lets the robot's onboard camera capture and store encrypted " +
                        "photos of obstacles (and pets, when Pet snaps is enabled) on the robot during cleaning and patrol runs.\n\n" +
                        "LocalRock only downloads these photos directly from your robot when you open them, and never uploads " +
                        "them anywhere. Agreeing records obstacle-photo privacy consent on the robot."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmObstaclePhotoConsent = false
                        onToggleObstaclePhotos(true, true)
                    },
                ) { Text("Agree & turn on") }
            },
            dismissButton = {
                TextButton(onClick = { confirmObstaclePhotoConsent = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CarpetScreen(
    settings: RobotSettings,
    features: List<BetaFeatureState>,
    onCarpetModeChange: (Int) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    val carpetMode = settings.carpetMode
    val options = carpetModeOptions(carpetMode, settings.carpetDynamicLiftSeen)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Carpet cleaning") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        CenteredContent {
            LazyColumn(contentPadding = padding) {
                item {
                    SettingRowClickable(
                        icon = Icons.Default.GridView,
                        iconTint = AppColors.Good,
                        title = "Carpet mode",
                        subtitle = options.getOrElse(carpetMode) { "Mode $carpetMode" },
                        onClick = { showDialog = true },
                    )
                }
                items(features, key = { it.def.id }) { f ->
                    HorizontalDivider(Modifier.padding(start = 72.dp))
                    FeatureToggleRow(f, onToggle)
                }
            }
        }
    }
    if (showDialog) {
        ChoicePickerDialog(
            title = "Carpet mode",
            choices = carpetModeChoices(settings),
            selected = carpetMode,
            onSelect = { onCarpetModeChange(it); showDialog = false },
            onDismiss = { showDialog = false },
        )
    }
}

private const val BETA_FEATURES_ISSUE_URL = "https://github.com/DonSidro/LocalRock/issues/55"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BetaFeaturesScreen(
    features: List<BetaFeatureState>,
    loading: Boolean,
    unlisted: List<AdvertisedFeature>,
    onToggle: (String, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    var showUnlisted by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Beta features") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        CenteredContent {
            LazyColumn(contentPadding = padding) {
                item {
                    Text(
                        "Options your robot reports as supported. Once on, the robot uses them during its cleaning cycle.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                if (loading) {
                    item {
                        Text(
                            "Checking your robot…",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else if (features.isEmpty() && unlisted.isEmpty()) {
                    item {
                        Text(
                            "Your robot doesn't report any beta features.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                items(features, key = { it.def.id }) { f ->
                    Column {
                        SettingRowSwitch(
                            icon = Icons.Default.Science,
                            iconTint = AppColors.AccentCyan,
                            title = f.def.title,
                            subtitle = f.def.description,
                            checked = f.enabled,
                            onCheckedChange = { onToggle(f.def.id, it) },
                        )
                        Text(
                            "Robot reply: ${f.raw}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 76.dp, end = 16.dp, bottom = 10.dp),
                        )
                        HorizontalDivider(Modifier.padding(start = 72.dp))
                    }
                }
                if (unlisted.isNotEmpty()) {
                    item {
                        Surface(onClick = { showUnlisted = !showUnlisted }, color = Color.Transparent) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Also advertised by your robot", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${unlisted.size} features with no controls yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    if (showUnlisted) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (showUnlisted) "Hide" else "Show",
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                    if (showUnlisted) {
                        item {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text(
                                    "These are the feature bits your robot reports that LocalRock has no switch for. " +
                                        "Tell us which you want, and your robot model, on GitHub.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = { uriHandler.openUri(BETA_FEATURES_ISSUE_URL) }) {
                                    Text("Report on GitHub")
                                }
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    Text("Feature", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text("Bit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        items(unlisted, key = { it.bit }) { f ->
                            Column(Modifier.padding(horizontal = 16.dp)) {
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                    Text(
                                        f.name ?: "Unnamed",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (f.name == null) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                                    )
                                    Text(f.bit.toString(), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingRowClickable(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, enabled = enabled, color = Color.Transparent) {
        Row(
            modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.38f).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = iconTint.copy(alpha = 0.12f), modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), iconTint) }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun SettingRowInfo(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    valueSupporting: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(shape = RoundedCornerShape(12.dp), color = iconTint.copy(alpha = 0.12f), modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), iconTint) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (valueSupporting != null) {
                Text(valueSupporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FirmwareUpdateRow(state: FirmwareUpdateState, onCheck: () -> Unit) {
    val checking = state is FirmwareUpdateState.Checking
    val value: String
    val supporting: String?
    val tint: Color
    when (state) {
        FirmwareUpdateState.Idle -> {
            value = "Check for updates"
            supporting = "Ask the cloud whether newer firmware is available."
            tint = MaterialTheme.colorScheme.primary
        }
        FirmwareUpdateState.Checking -> {
            value = "Checking…"
            supporting = null
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        }
        is FirmwareUpdateState.UpToDate -> {
            value = "Up to date"
            supporting = state.current?.let { "Installed: $it" }
            tint = AppColors.Good
        }
        is FirmwareUpdateState.Available -> {
            value = if (state.force) "Update required" else "Update available"
            supporting = buildString {
                append(state.current ?: "?"); append("  →  "); append(state.latest ?: "?")
                state.notes?.takeIf { it.isNotBlank() }?.let { append("\n"); append(it) }
            }
            tint = MaterialTheme.colorScheme.primary
        }
        is FirmwareUpdateState.Unavailable -> {
            value = "Check unavailable"
            supporting = state.reason
            tint = AppColors.Warn
        }
    }
    Surface(onClick = onCheck, enabled = !checking, color = Color.Transparent) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = tint.copy(alpha = 0.12f), modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.SystemUpdate, null, Modifier.size(22.dp), tint) }
            }
            Column(Modifier.weight(1f)) {
                Text("Firmware updates", style = MaterialTheme.typography.bodyLarge)
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (supporting != null) {
                    Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (checking) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Refresh, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
internal fun SettingRowSwitch(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(shape = RoundedCornerShape(12.dp), color = iconTint.copy(alpha = 0.12f), modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), iconTint) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoteControlScreen(
    onMove: (velocity: Double, omega: Double) -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Remote Control") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        CenteredContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "Tap to move the robot",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(48.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RcButton(Icons.Default.KeyboardArrowUp, "Forward") { onMove(0.3, 0.0) }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RcButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Turn left") { onMove(0.0, 0.3) }
                        FilledIconButton(
                            onClick = onStop,
                            modifier = Modifier.size(72.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Icon(Icons.Default.Stop, "Stop", Modifier.size(32.dp))
                        }
                        RcButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Turn right") { onMove(0.0, -0.3) }
                    }
                    RcButton(Icons.Default.KeyboardArrowDown, "Backward") { onMove(-0.3, 0.0) }
                }
                Spacer(Modifier.height(32.dp))
                Text(
                    "Each tap moves the robot for 1.5 seconds",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RcButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(72.dp),
    ) {
        Icon(icon, contentDescription, Modifier.size(32.dp))
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinGoScreen(
    parsedMap: ParsedMap?,
    busy: Boolean,
    onGoto: (x: Int, y: Int, onSent: () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    var tapPoint by remember { mutableStateOf<Offset?>(null) }
    var imageSize by remember { mutableStateOf(IntSize.Zero) }
    var sent by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pin & Go") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    if (tapPoint != null && parsedMap != null && !sent) {
                        TextButton(enabled = !busy, onClick = {
                            val tp = tapPoint ?: return@TextButton
                            val pm = parsedMap ?: return@TextButton
                            if (imageSize.width > 0 && imageSize.height > 0) {
                                // app_goto_target takes robot millimetres, not bitmap cells (#34).
                                val (xMm, yMm) = pm.canvasToMm(tp, imageSize.width.toFloat(), imageSize.height.toFloat())
                                onGoto(xMm, yMm) { if (tapPoint == tp) sent = true }
                            }
                        }) { Text("Go") }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (parsedMap == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Default.Map, null, Modifier.size(48.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Map not loaded", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Go back to the main screen and wait for the map to load",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp),
                        )
                    }
                }
            } else {
                val bitmap = rememberMapBitmap(parsedMap)
                val aspectRatio = parsedMap.width.toFloat() / parsedMap.height.toFloat()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio)
                            .onSizeChanged { imageSize = it }
                            .pointerInput(parsedMap) {
                                detectTapGestures { offset ->
                                    tapPoint = offset
                                    sent = false
                                }
                            },
                    ) {
                        drawImage(
                            image = bitmap,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(bitmap.width, bitmap.height),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                            filterQuality = FilterQuality.None,
                        )
                        tapPoint?.let { tp ->
                            drawCircle(color = AppColors.AccentRed.copy(alpha = 0.85f), radius = 22f, center = tp)
                            drawCircle(color = Color.White, radius = 9f, center = tp)
                        }
                    }
                }
                Text(
                    text = when {
                        sent -> "Command sent! Robot is heading there."
                        tapPoint != null -> "Target set — tap Go to send the robot there."
                        else -> "Tap on the map to set a destination."
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}


private fun oneDecimal(value: Float): String {
    val scaled = (value * 10f).roundToInt()
    return "${scaled / 10}.${(scaled % 10).absoluteValue}"
}


private fun timelineOffset(seconds: Long): String {
    val total = seconds.coerceAtLeast(0L)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    return if (hours > 0) "+$hours:${minutes.toString().padStart(2, '0')}h" else "+${minutes}m"
}
