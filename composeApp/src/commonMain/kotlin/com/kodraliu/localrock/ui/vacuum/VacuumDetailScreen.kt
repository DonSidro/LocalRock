package com.kodraliu.localrock.ui.vacuum

import com.kodraliu.localrock.ui.adaptive.awayFromFold
import com.kodraliu.localrock.ui.adaptive.AboveAndBelowFold
import com.kodraliu.localrock.ui.adaptive.AppTopBar
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.BatteryUnknown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Battery1Bar
import androidx.compose.material.icons.filled.Battery2Bar
import androidx.compose.material.icons.filled.Battery3Bar
import androidx.compose.material.icons.filled.Battery4Bar
import androidx.compose.material.icons.filled.Battery5Bar
import androidx.compose.material.icons.filled.Battery6Bar
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kodraliu.localrock.shared.vacuum.camera.experimentalCameraSupported
import com.kodraliu.localrock.shared.webrtc.liveViewSupported
import androidx.compose.material.icons.filled.Videocam
import com.kodraliu.localrock.shared.model.Scene
import com.kodraliu.localrock.shared.notify.CLEANING_STATES
import com.kodraliu.localrock.shared.vacuum.CleanProgress
import com.kodraliu.localrock.shared.vacuum.DockCapabilities
import com.kodraliu.localrock.shared.http.currentEpochSeconds
import kotlinx.datetime.Instant
import com.kodraliu.localrock.shared.vacuum.DockErrorCodes
import com.kodraliu.localrock.shared.vacuum.DockSettings
import com.kodraliu.localrock.shared.vacuum.FloorMap
import com.kodraliu.localrock.shared.vacuum.MopRoute
import com.kodraliu.localrock.shared.vacuum.RoomCleanMode
import com.kodraliu.localrock.shared.vacuum.SWITCH_MAP_MODE_SMART
import com.kodraliu.localrock.shared.vacuum.VacuumErrorCodes
import com.kodraliu.localrock.shared.vacuum.VacuumFanPower
import com.kodraliu.localrock.shared.vacuum.VacuumRepository
import com.kodraliu.localrock.shared.vacuum.VacuumStateCodes
import com.kodraliu.localrock.shared.vacuum.VacuumStatus
import com.kodraliu.localrock.shared.vacuum.WaterBoxMode
import com.kodraliu.localrock.shared.vacuum.isCustomizeModeSet
import com.kodraliu.localrock.shared.vacuum.isSmartModeSet
import com.kodraliu.localrock.shared.vacuum.mapNameBlocker
import com.kodraliu.localrock.shared.vacuum.roomCleanModesFor
import com.kodraliu.localrock.shared.vacuum.washFrequencyLabel
import com.kodraliu.localrock.shared.vacuum.map.ParsedMap
import com.kodraliu.localrock.shared.vacuum.map.ParsedMapRoom
import com.kodraliu.localrock.shared.vacuum.map.MapObstacle
import com.kodraliu.localrock.shared.vacuum.map.isErasedMm
import com.kodraliu.localrock.shared.vacuum.modelSubtitle
import com.kodraliu.localrock.ui.AppColors
import com.kodraliu.localrock.ui.adaptive.LocalWindowLayout
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.ScaffoldDefaults
import com.kodraliu.localrock.ui.adaptive.LayoutMode
import com.kodraliu.localrock.ui.adaptive.hingeInWindowPx
import com.kodraliu.localrock.ui.adaptive.isVerticalFold
import com.kodraliu.localrock.ui.adaptive.SplitAtFold
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.SegmentedButton
import org.jetbrains.compose.resources.stringResource
import com.kodraliu.localrock.resources.Res
import com.kodraliu.localrock.resources.duo_status
import com.kodraliu.localrock.resources.duo_cleaning_mode
import com.kodraliu.localrock.resources.duo_cleaning_mode_more
import com.kodraliu.localrock.resources.duo_dock
import com.kodraliu.localrock.resources.duo_rooms_hint_none
import com.kodraliu.localrock.resources.duo_rooms_hint
import com.kodraliu.localrock.resources.duo_other_rooms
import com.kodraliu.localrock.resources.duo_room_settings
import com.kodraliu.localrock.resources.duo_reorder
import com.kodraliu.localrock.resources.duo_move_up
import com.kodraliu.localrock.resources.duo_move_down
import com.kodraliu.localrock.resources.duo_clean_one_room
import com.kodraliu.localrock.resources.duo_clean_rooms
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.CompositionLocalProvider
import com.kodraliu.localrock.ui.adaptive.WindowLayout
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import com.kodraliu.localrock.resources.duo_live
import com.kodraliu.localrock.resources.duo_camera
import com.kodraliu.localrock.resources.duo_map
import com.kodraliu.localrock.resources.duo_remote_hint
import com.kodraliu.localrock.resources.duo_pin_go
import com.kodraliu.localrock.resources.duo_back_to_dock
import com.kodraliu.localrock.resources.duo_battery
import com.kodraliu.localrock.resources.duo_map_tools
import kotlinx.coroutines.delay


private val FAN_OPTIONS = listOf(
    VacuumFanPower.QUIET to "Quiet",
    VacuumFanPower.BALANCED to "Standard",
    VacuumFanPower.TURBO to "Strong",
    VacuumFanPower.MAX to "MAX",
)

/** A room can also go without suction, the official app's mop-only setting. */
private val ROOM_FAN_OPTIONS = listOf(VacuumFanPower.OFF to "Off") + FAN_OPTIONS

private val WATER_OPTIONS = listOf(
    WaterBoxMode.OFF to "Off",
    WaterBoxMode.LOW to "Low",
    WaterBoxMode.MEDIUM to "Med",
    WaterBoxMode.HIGH to "High",
)

private val ROUTE_OPTIONS = listOf(
    MopRoute.STANDARD to "Standard",
    MopRoute.DEEP to "Deep",
    MopRoute.DEEP_PLUS to "Deep+",
    MopRoute.FAST to "Fast",
)

private val DEEP_ROUTES = setOf(MopRoute.DEEP, MopRoute.DEEP_PLUS)



@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun VacuumDetailScreen(
    viewModel: VacuumViewModel,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onZoneClean: () -> Unit,
    onMapEdit: () -> Unit,
    onSchedule: () -> Unit,
    onCamera: () -> Unit,
    onRemote: () -> Unit,
    onPinGo: () -> Unit,
    onHistory: () -> Unit,
) {
    val status by viewModel.status.collectAsState()
    val cleanProgress by viewModel.cleanProgress.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val mapRotation by viewModel.mapRotation.collectAsState()
    val map3DYaw by viewModel.map3DYaw.collectAsState()
    val map3DTilt by viewModel.map3DTilt.collectAsState()
    val map3D by viewModel.map3D.collectAsState()
    val supportsSmartPlan by viewModel.supportsSmartPlan.collectAsState()
    val supportsWaterSlide by viewModel.supportsWaterSlide.collectAsState()
    val supportsVacuumThenMop by viewModel.supportsVacuumThenMop.collectAsState()
    val supportsVacuumThenMopRepeat by viewModel.supportsVacuumThenMopRepeat.collectAsState()
    val supportsCleanEfficiency by viewModel.supportsCleanEfficiency.collectAsState()
    val supportsPetSearch by viewModel.supportsPetSearch.collectAsState()
    val liveMap by viewModel.repository.parsedMap.collectAsState()
    val lastKnown by viewModel.lastKnown.collectAsState()
    val lastKnownMap by viewModel.lastKnownMap.collectAsState()
    // A robot carried to its dock keeps its old map position until it re-localizes, so draw it at the charger.
    // While the robot does not answer, its last map (with where it was last seen) stands in.
    val parsedMap = remember(liveMap, status.state) { liveMap?.withRobotOnDock(isDocked(status.state)) } ?: lastKnownMap
    val offlineLines = remember(lastKnown) {
        lastKnown?.let { lastKnownLines(it, Instant.fromEpochSeconds(currentEpochSeconds())) } ?: emptyList()
    }
    val floorMaps by viewModel.repository.floorMaps.collectAsState()
    val currentFloorFlag by viewModel.repository.currentFloorFlag.collectAsState()
    val switchingFloor by viewModel.repository.floorSwitchLoading.collectAsState()
    val maxFloorMaps by viewModel.repository.maxFloorMaps.collectAsState()
    val unsavedMap by viewModel.repository.unsavedMapPresent.collectAsState()
    val mopMode by viewModel.repository.mopMode.collectAsState()
    val roomCleanModes by viewModel.repository.roomCleanModes.collectAsState()
    val dockSettings by viewModel.repository.dockSettings.collectAsState()
    val videoEnabled by viewModel.videoEnabled.collectAsState()
    val cameraAvailable = videoEnabled && liveViewSupported && experimentalCameraSupported(viewModel.modelName)
    val dockCapabilities by viewModel.dockCapabilities.collectAsState()
    var selectedRoomIds by remember(currentFloorFlag, switchingFloor) { mutableStateOf(emptyList<Int>()) }

    var sessionRoomIds by remember(currentFloorFlag, switchingFloor) { mutableStateOf(emptyList<Int>()) }
    var panel by remember { mutableStateOf<DetailPanel?>(null) }
    var openObstacle by remember { mutableStateOf<MapObstacle?>(null) }
    val layout = LocalWindowLayout.current
    val twoPane = layout.twoPane
    // Short windows (iPhone Duo's outer display, phones in landscape) put the controls in a side rail.
    val sideBars = layout.sideBars
    val tabletop = layout.mode == LayoutMode.Tabletop
    BackHandler(enabled = twoPane && !tabletop && sidePaneShowsPanel(panel)) { panel = null }
    val routines by viewModel.routines.collectAsState()
    var recoverLoading by remember { mutableStateOf(false) }
    var recoverTick by remember { mutableIntStateOf(0) }
    var renamingMap by remember { mutableStateOf<FloorMap?>(null) }
    var deletingMap by remember { mutableStateOf<FloorMap?>(null) }
    var backingUpMap by remember { mutableStateOf<FloorMap?>(null) }
    var backingUpPicture by remember { mutableStateOf<ParsedMap?>(null) }
    var restoringMap by remember { mutableStateOf<FloorMap?>(null) }
    var restoringPicture by remember { mutableStateOf<ParsedMap?>(null) }
    var choosingMapToKeep by remember { mutableStateOf(false) }
    var lastCleanArea by remember { mutableStateOf<Long?>(null) }
    var cleaningCount by remember { mutableIntStateOf(1) }
    // The map's pan/zoom lives here so it survives the compact ↔ two-pane switch.
    val mapViewport = remember { LiveMapViewport() }


    val sessionRoomNames = remember(sessionRoomIds, status.state, parsedMap) {
        if (status.state == VacuumStateCodes.SEGMENT_CLEANING && sessionRoomIds.isNotEmpty()) {
            val byId = parsedMap?.rooms?.associateBy { it.id } ?: emptyMap()
            sessionRoomIds.map { id -> byId[id]?.name ?: "Room $id" }
        } else {
            emptyList()
        }
    }

    LaunchedEffect(status.cleanArea) {
        if ((status.cleanArea ?: 0L) > 0L) lastCleanArea = status.cleanArea
    }
    LaunchedEffect(status.cleanSequenceType) {
        if (status.cleanSequenceType == 1) cleaningCount = 1
    }
    // The first request can go out before the robot link is up, so retry until the list arrives.
    // map_status and lab_status change when a map is saved, deleted or switched (also from the
    // official app), so the list is read again then and the floor picker stays current.
    LaunchedEffect(status.mapStatus, status.labStatus) {
        do {
            runCatching { viewModel.repository.fetchFloorMaps() }
            if (!viewModel.repository.floorMapsLoaded.value) delay(MAP_LIST_RETRY_MS)
        } while (!viewModel.repository.floorMapsLoaded.value)
    }
    LaunchedEffect(panel == DetailPanel.CleaningMode) {
        if (panel == DetailPanel.CleaningMode) runCatching { viewModel.repository.fetchMopMode() }
    }
    val perRoomMode = isCustomizeModeSet(status.fanPower, status.waterBoxCustomMode, mopMode)
    // Null while the robot's room settings are being read, false when that failed. Saving is only
    // offered once they are known, or the defaults shown meanwhile would overwrite them.
    var roomModesLoaded by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(panel == DetailPanel.CleaningMode, perRoomMode) {
        roomModesLoaded = null
        if (panel == DetailPanel.CleaningMode && perRoomMode) {
            roomModesLoaded = runCatching { viewModel.repository.fetchRoomCleanModes() }.isSuccess
        }
    }
    // The side pane's room list shows each room's own suction and water.
    LaunchedEffect(twoPane && panel == DetailPanel.Rooms, perRoomMode) {
        if (twoPane && panel == DetailPanel.Rooms && perRoomMode) runCatching { viewModel.repository.fetchRoomCleanModes() }
    }
    LaunchedEffect(panel == DetailPanel.Dock) {
        if (panel == DetailPanel.Dock) runCatching { viewModel.repository.fetchDockSettings() }
    }
    LaunchedEffect(panel == DetailPanel.Routines) {
        if (panel == DetailPanel.Routines) viewModel.loadRoutines()
    }

    LaunchedEffect(panel == DetailPanel.Maps, recoverTick) {
        if (panel == DetailPanel.Maps) {
            recoverLoading = true
            runCatching { viewModel.repository.fetchFloorMaps() }
            recoverLoading = false
        }
    }

    var confirmFindPet by remember { mutableStateOf(false) }
    val onMoreAction: (MoreAction) -> Unit = { action ->
        when (action) {
            MoreAction.ROOMS -> panel = DetailPanel.Rooms
            MoreAction.DOCK -> panel = DetailPanel.Dock
            MoreAction.MAPS -> panel = DetailPanel.Maps
            MoreAction.ROUTINES -> panel = DetailPanel.Routines
            MoreAction.ZONES -> { panel = null; onZoneClean() }
            MoreAction.PIN_GO -> { panel = null; onPinGo() }
            MoreAction.REMOTE -> { panel = null; onRemote() }
            MoreAction.SCHEDULE -> { panel = null; onSchedule() }
            MoreAction.CAMERA -> { panel = null; onCamera() }
            MoreAction.HISTORY -> { panel = null; onHistory() }
            MoreAction.EDIT_MAP -> { panel = null; onMapEdit() }
            MoreAction.FIND_PET -> { panel = null; confirmFindPet = true }
        }
    }

    if (confirmFindPet) {
        AlertDialog(
            onDismissRequest = { confirmFindPet = false },
            title = { Text("Find my pet?") },
            text = { Text("The robot leaves its dock and patrols the home with its camera. It can only start while docked and not cleaning.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFindPet = false
                    viewModel.run("Looking for your pet") { it.startPetSearch() }
                }) { Text("Start") }
            },
            dismissButton = { TextButton(onClick = { confirmFindPet = false }) { Text("Cancel") } }, modifier = Modifier.awayFromFold()
        )
    }

    val onLoadMap: () -> Unit = { viewModel.refreshMap() }
    val onRecover: () -> Unit = { panel = DetailPanel.Maps }
    val onRoomTap: (Int) -> Unit = { roomId ->
        selectedRoomIds = if (roomId in selectedRoomIds)
            selectedRoomIds.filter { it != roomId }
        else selectedRoomIds + roomId
    }
    val onFloorSwitch: (Int) -> Unit = { flag -> viewModel.run { it.switchFloor(flag) } }

    // Mode changes, shared by the Cleaning mode panel and the two-pane overview's chips.
    val vacuumThenMop = status.cleanSequenceType == 1
    val currentFan = status.fanPower?.takeUnless { it == VacuumFanPower.OFF } ?: VacuumFanPower.BALANCED
    val currentWater = status.waterBoxCustomMode?.takeUnless { it == WaterBoxMode.OFF }
        ?: if (supportsWaterSlide) WaterBoxMode.SLIDE_MEDIUM else WaterBoxMode.LOW
    val currentRoute = mopMode ?: MopRoute.STANDARD
    fun selectPlan(plan: CleanPlan, onError: ((String) -> Unit)? = null) {
        val (planFan, planWater, planRoute) = when (plan) {
            CleanPlan.SMART -> Triple(VacuumFanPower.SMART, WaterBoxMode.SMART, MopRoute.SMART)
            CleanPlan.MANUAL -> Triple(
                VacuumFanPower.BALANCED,
                if (supportsWaterSlide) WaterBoxMode.SLIDE_MEDIUM else WaterBoxMode.LOW,
                MopRoute.STANDARD,
            )
            CleanPlan.PER_ROOM -> Triple(VacuumFanPower.CUSTOM, WaterBoxMode.CUSTOM, MopRoute.CUSTOM)
        }
        viewModel.run(onError = onError) {
            if (vacuumThenMop) {
                it.setCleanSequenceType(0, planFan, planWater, planRoute)
            } else {
                it.setCleanMotorMode(planFan, planWater, planRoute)
            }
        }
    }
    /** [mode] as the Cleaning mode panel's tabs count them: 0 Vac & Mop, 1 Mop, 2 Vacuum, 3 Vac → Mop. */
    fun selectMode(mode: Int, onError: ((String) -> Unit)? = null) {
        val modeFan = if (mode == 1) VacuumFanPower.OFF else currentFan
        val modeWater = if (mode == 2) WaterBoxMode.OFF else currentWater
        val modeRoute = if (mode == 3 && !supportsCleanEfficiency &&
            currentRoute != MopRoute.STANDARD && currentRoute != MopRoute.FAST
        ) MopRoute.STANDARD else currentRoute
        viewModel.run(onError = onError) {
            if (mode == 3 || vacuumThenMop) {
                it.setCleanSequenceType(
                    if (mode == 3) 1 else 0, modeFan, modeWater, modeRoute,
                    if (mode == 3 && supportsVacuumThenMopRepeat) 1 else null,
                )
            } else if (modeFan == VacuumFanPower.OFF) {
                // The robot rejects turning suction off while water is also off.
                it.setWaterBoxMode(modeWater)
                it.setFanPower(modeFan)
            } else {
                it.setFanPower(modeFan)
                it.setWaterBoxMode(modeWater)
            }
        }
    }

    val onEmptyDustbin: () -> Unit = { viewModel.run { it.collectDust() } }
    val onWashMop: () -> Unit = { viewModel.run { it.washMop() } }
    val onDryMop: () -> Unit = { viewModel.run { it.startDryer() } }
    val onStopDry: () -> Unit = { viewModel.run { it.stopDryer() } }

    fun cleanSelectedRooms() {
        val toClean = selectedRoomIds
        if (toClean.isEmpty()) return
        val floor = currentFloorFlag
        val repeats = if (status.cleanSequenceType == 1) 1 else cleaningCount
        viewModel.run {
            it.cleanRooms(toClean, repeats, floor)
            sessionRoomIds = toClean
            if (selectedRoomIds == toClean) selectedRoomIds = emptyList()
        }
    }

    // One set of actions for the control band and the side rail, so the two cannot diverge.
    val controls = ControlActions(
        onClean = {
            sessionRoomIds = emptyList()
            val order = viewModel.defaultCleanOrder()
            viewModel.run("Cleaning started") { it.clean(order) }
        },
        onCleanRooms = { cleanSelectedRooms() },
        onClearSelection = { selectedRoomIds = emptyList() },
        onPause = { viewModel.run { it.pause() } },
        onResume = { viewModel.run("Cleaning resumed") { it.resumeCleaning() } },
        onStop = {
            sessionRoomIds = emptyList()
            viewModel.run { it.stopCleaning() }
        },
        onDock = {
            sessionRoomIds = emptyList()
            viewModel.run("Returning to dock") { it.dock() }
        },
        onCleaningMode = { panel = DetailPanel.CleaningMode },
        onMore = { panel = DetailPanel.More },
    )

    val PanelBody: @Composable (DetailPanel) -> Unit = { currentPanel ->
        when (currentPanel) {
            DetailPanel.More -> MoreActionsSheetContent(cameraAvailable = cameraAvailable, showFindPet = supportsPetSearch, onAction = onMoreAction)

            DetailPanel.Routines -> RoutinesSheetContent(
                state = routines,
                busy = busy,
                onRun = { scene ->
                    panel = null
                    viewModel.runRoutine(scene)
                },
                onRetry = { viewModel.loadRoutines() },
            )

            DetailPanel.Rooms -> if (twoPane) RoomsPaneContent(
                rooms = parsedMap?.rooms ?: emptyList(),
                selectedRoomIds = selectedRoomIds,
                busy = busy,
                summary = { roomId ->
                    val own = if (perRoomMode) roomCleanModes.firstOrNull { it.segment == roomId } else null
                    when {
                        own != null -> roomModeSummary(own)
                        isSmartModeSet(status.fanPower, status.waterBoxCustomMode, mopMode) -> CleanPlan.SMART.label
                        else -> roomModeSummary(RoomCleanMode(roomId, status.fanPower ?: VacuumFanPower.BALANCED, status.waterBoxCustomMode ?: WaterBoxMode.OFF, currentRoute))
                    }
                },
                onReorder = { selectedRoomIds = it },
                onRoomToggle = onRoomTap,
                onRoomSettings = { panel = DetailPanel.CleaningMode },
                onCleanRooms = {
                    panel = null
                    cleanSelectedRooms()
                },
                onLoadMap = {
                    panel = null
                    viewModel.refreshMap()
                },
                onDefaultOrder = { panel = DetailPanel.Order },
            ) else RoomsSheetContent(
                rooms = parsedMap?.rooms ?: emptyList(),
                selectedRoomIds = selectedRoomIds,
                busy = busy,
                onRoomToggle = onRoomTap,
                onCleanRooms = {
                    panel = null
                    cleanSelectedRooms()
                },
                onLoadMap = {
                    panel = null
                    viewModel.refreshMap()
                },
                onDefaultOrder = {
                    panel = DetailPanel.Order
                },
            )

            DetailPanel.Order -> CleanOrderSheetContent(
                rooms = parsedMap?.rooms ?: emptyList(),
                savedOrder = remember(currentFloorFlag) { viewModel.defaultCleanOrder() },
                busy = busy,
                onSave = { order ->
                    panel = null
                    viewModel.saveDefaultCleanOrder(order)
                },
                onRemove = {
                    panel = null
                    viewModel.removeDefaultCleanOrder()
                },
            )

            DetailPanel.Dock -> DockSheetContent(
                status = status,
                busy = busy,
                dockSettings = dockSettings,
                dockCapabilities = dockCapabilities,
                onEmptyDustbin = { panel = null; onEmptyDustbin() },
                onWashMop = { panel = null; onWashMop() },
                // Dry keeps the sheet open so the drying status row appears in place.
                onDryMop = onDryMop,
                onStopDry = onStopDry,
                onWashModeChange = { mode -> viewModel.run { repo -> repo.setWashMode(mode) } },
                onWashFrequencyChange = { mode, minutes -> viewModel.run { repo -> repo.setWashFrequency(mode, minutes) } },
                onAutoEmptyModeChange = { mode -> viewModel.run { repo -> repo.setAutoEmptyMode(mode) } },
            )

            DetailPanel.CleaningMode -> {
                val fan = currentFan
                val water = currentWater
                val route = currentRoute
                // A refusal is shown in the sheet; the screen's own message would be behind it.
                var modeError by remember { mutableStateOf<String?>(null) }
                fun runMode(successMessage: String? = null, action: suspend (VacuumRepository) -> Unit) {
                    modeError = null
                    viewModel.run(successMessage, onError = { modeError = it }, action = action)
                }
                CleaningModeSheetContent(
                    currentFanPower = status.fanPower,
                    currentWaterMode = status.waterBoxCustomMode,
                    currentRoute = mopMode,
                    currentSequenceType = status.cleanSequenceType,
                    cleaningCount = cleaningCount,
                    busy = busy,
                    supportsSmartPlan = supportsSmartPlan,
                    supportsVacuumThenMop = supportsVacuumThenMop,
                    supportsCleanEfficiency = supportsCleanEfficiency,
                    supportsDeepRoute = viewModel.supportsDeepRoute,
                    rooms = parsedMap?.rooms ?: emptyList(),
                    roomCleanModes = roomCleanModes,
                    roomModesLoaded = roomModesLoaded,
                    error = modeError,
                    onPlanSelected = { plan -> modeError = null; selectPlan(plan) { modeError = it } },
                    onModeSelected = { mode -> modeError = null; selectMode(mode) { modeError = it } },
                    onSaveRoomModes = { modes -> runMode("Room settings saved") { it.saveRoomCleanModes(modes) } },
                    onFanPowerSelected = { level -> runMode {
                        if (vacuumThenMop) it.setCleanMotorMode(level, water, route) else it.setFanPower(level)
                    } },
                    onWaterModeSelected = { level -> runMode {
                        if (vacuumThenMop) it.setCleanMotorMode(fan, level, route) else it.setWaterBoxMode(level)
                    } },
                    onRouteSelected = { mode -> runMode {
                        if (vacuumThenMop) it.setCleanMotorMode(fan, water, mode) else it.setMopMode(mode)
                    } },
                    onCountChange = { cleaningCount = it },
                )
            }

            DetailPanel.Maps -> MapsSheetContent(
                floorMaps = floorMaps,
                currentFloorFlag = currentFloorFlag,
                loading = recoverLoading,
                busy = busy,
                blockedReason = viewModel.repository.mapManageBlockedReason(status.state),
                canAddMap = floorMaps.size < (maxFloorMaps ?: 1),
                unsavedMap = unsavedMap,
                mapSaving = status.mapSavingEnabled,
                multiLevel = status.multiLevelEnabled,
                smartSwitching = status.switchMapMode?.let { it == SWITCH_MAP_MODE_SMART },
                onMultiLevelChange = { on ->
                    when {
                        on -> viewModel.run("Multi-level maps on") { it.setMultiLevel(true, null) }
                        floorMaps.size > 1 -> choosingMapToKeep = true
                        else -> viewModel.run("Multi-level maps off") { it.setMultiLevel(false, null) }
                    }
                },
                onSmartSwitchingChange = { smart -> viewModel.run { it.setSmartMapSwitching(smart) } },
                onEnableMapSaving = { viewModel.run("Map saving on") { it.enableMapSaving() } },
                onLoad = { flag ->
                    panel = null
                    viewModel.run { it.switchFloor(flag) }
                },
                onRename = { renamingMap = it },
                onDelete = { deletingMap = it },
                onBackup = { floor, picture ->
                    backingUpPicture = picture
                    backingUpMap = floor
                },
                onRestore = { floor, picture ->
                    restoringPicture = picture
                    restoringMap = floor
                },
                loadSavedMap = { flag, backup -> viewModel.repository.fetchSavedMap(flag, backup) },
                onStartMapping = {
                    panel = null
                    viewModel.run("Mapping started") { it.startMapping() }
                },
                onSaveNewMap = { viewModel.run("New map saved") { it.saveNewMap() } },
                onRecheck = { recoverTick++ },
            )
        }
    }

    // Status + controls live in one band so the phone layouts cannot silently diverge. With a side
    // rail the buttons are in the rail and only the room selection and the status stay below the map.
    val ControlBand: @Composable () -> Unit = {
        Column {
            if (sideBars && selectedRoomIds.isNotEmpty()) {
                ControlChips(status, selectedRoomIds.size, controls, showModeChip = false, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            }
            StatusBar(
                status = status,
                cleanProgress = cleanProgress,
                lastCleanArea = lastCleanArea,
                onHistory = onHistory,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = if (sideBars) 16.dp else 10.dp),
            )
            if (!sideBars) {
                ControlBar(
                    status = status,
                    busy = busy,
                    selectedRoomCount = selectedRoomIds.size,
                    actions = controls,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }

    val MapHero: @Composable (Modifier, Boolean) -> Unit = { modifier, toolbar ->
        MapHeroSection(
            deviceId = viewModel.repository.duid,
            parsedMap = parsedMap,
            offlineLines = offlineLines,
            busy = busy,
            selectedRoomIds = selectedRoomIds,
            sessionRoomNames = sessionRoomNames,
            floorMaps = floorMaps,
            currentFloorFlag = currentFloorFlag,
            rotationDegrees = mapRotation,
            yaw3D = map3DYaw,
            onYawBy = viewModel::turnMap3DBy,
            tilt3D = map3DTilt,
            onTiltBy = viewModel::tiltMap3DBy,
            is3D = map3D,
            onLoadMap = onLoadMap,
            onRecover = onRecover,
            onRoomTap = onRoomTap,
            onObstacleTap = { openObstacle = it },
            onFloorSwitch = onFloorSwitch,
            onEditMap = onMapEdit,
            // Each view keeps its own heading: this button turns whichever one is showing.
            onRotate = { if (map3D) viewModel.turnMap3DBy(90f) else viewModel.rotateMap90() },
            onToggle3D = { viewModel.setMap3D(!map3D) },
            mapViewport = mapViewport,
            faintRoute = status.state !in CLEANING_STATES && status.state != VacuumStateCodes.PAUSED,
            toolbar = toolbar,
            modifier = modifier,
        )
    }

    // Over the map (short windows, the two-pane map pane) the bar takes the map's black, so the map
    // reads as filling the screen with the title on top of it.
    val mapBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = MAP_HERO_BACKGROUND,
        titleContentColor = Color.White,
        navigationIconContentColor = Color.White,
        actionIconContentColor = Color.White,
    )
    val TopBar: @Composable (overMap: Boolean) -> Unit = { overMap ->
        AppTopBar(
            title = {
                Column {
                    Text(viewModel.deviceName, style = MaterialTheme.typography.titleLarge)
                    modelSubtitle(viewModel.deviceName, viewModel.modelDisplayName)?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (overMap) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            navigationIcon = {
                if (!twoPane || panel == null) IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                }
            },
            actions = {
                if (cameraAvailable) {
                    IconButton(onClick = { onMoreAction(MoreAction.CAMERA) }) {
                        Icon(Icons.Default.Videocam, contentDescription = "Video")
                    }
                }
                // Two panes with top bars: the overview's header has the gear. With a side rail
                // (foldable, unfolded) settings and the ⋯ menu go in the rail with Back.
                if (!twoPane || sideBars) {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
                if (twoPane && sideBars) {
                    IconButton(onClick = { panel = DetailPanel.More }) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "More actions")
                    }
                }
            },
            colors = if (overMap) mapBarColors else TopAppBarDefaults.topAppBarColors(),
            rail = if (sideBars && !twoPane) ({ ControlRail(status, busy, selectedRoomIds.size, controls, onBack, onSettings) }) else null,
        )
    }

    // Remote control in laptop pose starts with the first move, not with the fold, so folding the
    // phone never takes the robot out of whatever it is doing.
    val remoteScope = rememberCoroutineScope()
    var remoteStarted by remember { mutableStateOf(false) }
    var pendingMove by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun endRemote() {
        pendingMove?.cancel()
        pendingMove = null
        if (remoteStarted) {
            remoteStarted = false
            viewModel.run { it.stopRemoteControl() }
        }
    }
    val onRemoteMove: (Double, Double) -> Unit = { velocity, omega ->
        // Never queue a second drive command behind a slow start, or move after Stop.
        if (!busy && pendingMove?.isActive != true) {
            pendingMove = remoteScope.launch {
                try {
                    if (!remoteStarted) {
                        remoteStarted = true
                        viewModel.repository.startRemoteControl()
                    }
                    coroutineContext.ensureActive()
                    viewModel.repository.moveRemote(velocity, omega, 1500)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    endRemote()
                }
            }
        }
    }
    if (tabletop) {
        DisposableEffect(viewModel) { onDispose { endRemote() } }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { endRemote() }
    }

    Scaffold(
        topBar = { if (!twoPane) TopBar(sideBars) },
        // Two panes and laptop pose place their own bars, so each pane takes its own insets.
        contentWindowInsets = if (twoPane) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
    ) { paddingValues ->
        when {
            tabletop -> TabletopLayout(
                title = viewModel.modelDisplayName ?: viewModel.deviceName,
                battery = status.battery,
                busy = busy,
                cameraAvailable = cameraAvailable,
                camera = { onClose ->
                    // The camera screen lays out for the top half alone, without the fold below it.
                    CompositionLocalProvider(LocalWindowLayout provides WindowLayout(LayoutMode.Compact)) {
                        CameraLiveViewScreen(viewModel = viewModel, onBack = onClose, embedded = true)
                    }
                },
                map = { modifier -> MapHero(modifier, false) },
                thumbnail = { modifier -> parsedMap?.let { SavedMapImage(it, modifier, rotationDegrees = mapRotation) } },
                onBack = onBack,
                onMove = onRemoteMove,
                onStop = { endRemote() },
                onPinGo = { endRemote(); onPinGo() },
                onDock = { endRemote(); controls.onDock() },
            )

            twoPane -> {
                val density = LocalDensity.current
                // iPhone Duo's inner display: the panes meet at the hinge, or at the middle when it is not reported.
                val hinge = if (layout.halfSplit) hingeInWindowPx()?.takeIf { it.isVerticalFold } else null
                var rowX by remember { mutableStateOf(0f) }
                Row(Modifier.fillMaxSize().onGloballyPositioned { rowX = it.positionInWindow().x }) {
                    val mapWidth = if (hinge != null) Modifier.width(with(density) { (hinge.left - rowX).coerceAtLeast(0f).toDp() }) else Modifier.weight(1f)
                    Column(mapWidth.fillMaxHeight().background(MAP_HERO_BACKGROUND)) {
                        TopBar(true)
                        MapHero(Modifier.weight(1f).fillMaxWidth(), true)
                    }
                    if (hinge != null) Spacer(Modifier.width(with(density) { hinge.width.toDp() }).fillMaxHeight())
                    else VerticalDivider()
                    val sideWidth = when {
                        hinge != null -> Modifier.weight(1f)
                        layout.halfSplit -> Modifier.fillMaxWidth(0.5f)
                        else -> Modifier.widthIn(min = 320.dp, max = 480.dp).fillMaxWidth(0.42f)
                    }
                    Column(
                        sideWidth
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom)),
                    ) {
                        Column(Modifier.weight(1f).fillMaxWidth()) {
                            val headed = panel.takeIf { sidePaneShowsPanel(it) }
                            if (headed != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { panel = null }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                    }
                                    Text(headed.title(), style = MaterialTheme.typography.titleLarge)
                                }
                                PanelBody(headed)
                            } else {
                                val smart = isSmartModeSet(status.fanPower, status.waterBoxCustomMode, mopMode)
                                StatusOverview(
                                    status = status,
                                    cleanProgress = cleanProgress,
                                    lastCleanArea = lastCleanArea,
                                    busy = busy,
                                    onHistory = onHistory,
                                    onSettings = onSettings.takeUnless { sideBars },
                                    modeChips = modeChipsFor(supportsSmartPlan || smart, supportsVacuumThenMop || vacuumThenMop),
                                    selectedChip = selectedModeChip(status.fanPower, status.waterBoxCustomMode, mopMode, status.cleanSequenceType),
                                    onChip = { chip ->
                                        when {
                                            chip == ModeChip.SMART -> selectPlan(CleanPlan.SMART)
                                            // Leaving SmartPlan or per-room settings needs the full panel's choices.
                                            smart || perRoomMode -> panel = DetailPanel.CleaningMode
                                            else -> selectMode(chip.tab)
                                        }
                                    },
                                    onModeDetails = { panel = DetailPanel.CleaningMode },
                                    dockKnown = status.dockType.let { it != null && it != 0 },
                                    dock = { DockControlTab(status, busy, onEmptyDustbin, onWashMop, onDryMop, onStopDry) },
                                )
                            }
                        }
                        // The rooms pane ends in its own Clean button.
                        if (panel != DetailPanel.Rooms) {
                            ControlBar(
                                status = status,
                                busy = busy,
                                selectedRoomCount = selectedRoomIds.size,
                                actions = controls,
                                showModeChip = false,
                                showMore = !sideBars,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }

            // The map is the screen. Status and controls sit in a fixed band beneath it so the hero
            // never scrolls out of view and the primary action never moves under the thumb.
            // On a partly folded iPhone Duo in laptop pose the map ends at the fold, controls below it.
            else -> AboveAndBelowFold(
                top = { MapHero(Modifier.fillMaxSize(), false) },
                bottom = { ControlBand() },
                modifier = Modifier.fillMaxSize().padding(paddingValues),
            )
        }
    }

    openObstacle?.let { obstacle ->
        ModalBottomSheet(onDismissRequest = { openObstacle = null }) {
            ObstacleSheetContent(obstacle, loadPhoto = { viewModel.repository.fetchObstaclePhoto(it) })
        }
    }

    if (!twoPane) panel?.let { current ->
        // The Maps sheet has map pictures and buttons below the fold, so it opens at full height.
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = current == DetailPanel.Maps)
        ModalBottomSheet(onDismissRequest = { panel = null }, sheetState = sheetState) { PanelBody(current) }
    }

    renamingMap?.let { floor ->
        RenameMapDialog(
            floor = floor,
            onConfirm = { name ->
                renamingMap = null
                viewModel.run("Map renamed") { it.renameFloorMap(floor.mapFlag, name) }
            },
            onDismiss = { renamingMap = null },
        )
    }

    if (choosingMapToKeep && floorMaps.isNotEmpty()) {
        KeepMapDialog(
            floorMaps = floorMaps,
            currentFloorFlag = currentFloorFlag,
            onConfirm = { keep ->
                choosingMapToKeep = false
                viewModel.run("Multi-level maps off") { it.setMultiLevel(false, keep) }
            },
            onDismiss = { choosingMapToKeep = false },
        )
    }

    deletingMap?.let { floor ->
        DeleteMapDialog(
            floor = floor,
            onConfirm = {
                deletingMap = null
                viewModel.run("Map deleted") { it.deleteFloorMap(floor.mapFlag) }
            },
            onDismiss = { deletingMap = null },
        )
    }

    backingUpMap?.let { floor ->
        BackupMapDialog(
            floor = floor,
            picture = backingUpPicture,
            onConfirm = {
                backingUpMap = null
                viewModel.run("Map backed up") { it.backupFloorMap(floor.mapFlag) }
            },
            onDismiss = { backingUpMap = null },
        )
    }

    restoringMap?.let { floor ->
        RestoreBackupDialog(
            floor = floor,
            picture = restoringPicture,
            onConfirm = {
                restoringMap = null
                viewModel.run("Map restored from backup") { it.restoreFloorMapBackup(floor.mapFlag) }
            },
            onDismiss = { restoringMap = null },
        )
    }
}


@Composable
private fun MapHeroSection(
    deviceId: String,
    parsedMap: ParsedMap?,
    offlineLines: List<String>,
    busy: Boolean,
    selectedRoomIds: List<Int>,
    sessionRoomNames: List<String>,
    floorMaps: List<FloorMap>,
    currentFloorFlag: Int,
    rotationDegrees: Int,
    yaw3D: Float,
    onYawBy: (Float) -> Unit,
    tilt3D: Float,
    onTiltBy: (Float) -> Unit,
    is3D: Boolean,
    onLoadMap: () -> Unit,
    onRecover: () -> Unit,
    onRoomTap: (Int) -> Unit,
    onObstacleTap: (MapObstacle) -> Unit,
    onFloorSwitch: (Int) -> Unit,
    onEditMap: () -> Unit,
    onRotate: () -> Unit,
    onToggle3D: () -> Unit,
    mapViewport: LiveMapViewport,
    faintRoute: Boolean,
    modifier: Modifier = Modifier,
    toolbar: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    // Black in both themes, as in the Roborock app: the bright room colours need it, and the gaps in
    // the plan then read as unscanned instead of grey floor.
    val heroBackground = MAP_HERO_BACKGROUND
    Box(
        modifier = modifier
            .clipToBounds()
            .background(heroBackground),
    ) {
        if (parsedMap != null) {
            VacuumMapImage(
                map = parsedMap,
                viewportScope = deviceId to currentFloorFlag,
                selectedRoomIds = selectedRoomIds,
                onRoomTap = onRoomTap,
                onObstacleTap = onObstacleTap,
                is3D = is3D,
                // The two views keep separate headings, so turning the 3D model never moves the 2D map.
                yawDegrees = if (is3D) yaw3D else rotationDegrees.toFloat(),
                onYawBy = onYawBy,
                tiltDegrees = tilt3D,
                onTiltBy = onTiltBy,
                providedMapViewport = mapViewport,
                faintRoute = faintRoute,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MapEmptyState(busy = busy, onLoadMap = onLoadMap, onRecover = onRecover, modifier = Modifier.fillMaxSize())
        }

        // Refresh and Edit map are the only controls on top of the map; camera, remote and map
        // recovery live in the More sheet so the hero reads as one surface. Edit sits in the
        // opposite corner so the two can't be confused, and only once there is a map to edit.
        if (toolbar) {
            MapToolbar(
                hasMap = parsedMap != null,
                busy = busy,
                is3D = is3D,
                floorMaps = floorMaps,
                currentFloorFlag = currentFloorFlag,
                onFloorSwitch = onFloorSwitch,
                onMaps = onRecover,
                onEditMap = onEditMap,
                onRotate = onRotate,
                onToggle3D = onToggle3D,
                onRefresh = onLoadMap,
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            )
        }

        if (!toolbar && parsedMap != null) {
            FilledTonalIconButton(
                onClick = onEditMap,
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp).size(48.dp),
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Edit map", modifier = Modifier.size(22.dp))
            }
        }

        if (!toolbar) FilledTonalIconButton(
            onClick = onLoadMap,
            enabled = !busy,
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(48.dp),
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            else Icon(Icons.Default.Refresh, contentDescription = "Refresh map", modifier = Modifier.size(22.dp))
        }

        if (!toolbar && parsedMap != null) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalIconButton(onClick = onToggle3D, modifier = Modifier.size(40.dp)) {
                    Text(if (is3D) "3D" else "2D", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                FilledTonalIconButton(onClick = onRotate, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.RotateRight, contentDescription = "Rotate map 90°", modifier = Modifier.size(20.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                // Beside the toolbar when there is one.
                .padding(start = if (toolbar) 76.dp else 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!toolbar && floorMaps.size > 1) {
                FloorPicker(
                    floorMaps = floorMaps,
                    currentFloorFlag = currentFloorFlag,
                    enabled = !busy,
                    onFloorSwitch = onFloorSwitch,
                )
            }
            if (sessionRoomNames.isNotEmpty()) {
                SessionRoomsBadge(roomNames = sessionRoomNames)
            }
            OfflineSnapshotBadge(offlineLines)
        }
    }
}

/**
 * The map's tools as one floating vertical bar at the map's leading edge (wide windows): maps,
 * edit, rotate, 2D/3D and refresh. With several saved maps, the maps button lists them to switch.
 */
@Composable
private fun MapToolbar(
    hasMap: Boolean,
    busy: Boolean,
    is3D: Boolean,
    floorMaps: List<FloorMap>,
    currentFloorFlag: Int,
    onFloorSwitch: (Int) -> Unit,
    onMaps: () -> Unit,
    onEditMap: () -> Unit,
    onRotate: () -> Unit,
    onToggle3D: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var floorsOpen by remember { mutableStateOf(false) }
    val toolsLabel = stringResource(Res.string.duo_map_tools)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
        modifier = modifier.semantics { contentDescription = toolsLabel },
    ) {
        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                IconButton(onClick = { if (floorMaps.size > 1) floorsOpen = true else onMaps() }, enabled = !busy) {
                    Icon(Icons.Default.Layers, contentDescription = floorMaps.find { it.mapFlag == currentFloorFlag }?.name ?: "Maps")
                }
                DropdownMenu(expanded = floorsOpen, onDismissRequest = { floorsOpen = false }) {
                    floorMaps.forEach { floor ->
                        val selected = floor.mapFlag == currentFloorFlag
                        DropdownMenuItem(
                            text = { Text(floor.name) },
                            leadingIcon = {
                                if (selected) Icon(Icons.Default.Check, contentDescription = "Loaded")
                                else Spacer(Modifier.size(24.dp))
                            },
                            onClick = {
                                floorsOpen = false
                                if (!selected) onFloorSwitch(floor.mapFlag)
                            },
                        )
                    }
                    DropdownMenuItem(text = { Text("Maps") }, onClick = { floorsOpen = false; onMaps() })
                }
            }
            if (hasMap) {
                IconButton(onClick = onEditMap) { Icon(Icons.Default.Edit, contentDescription = "Edit map") }
                IconButton(onClick = onRotate) { Icon(Icons.Default.RotateRight, contentDescription = "Rotate map 90°") }
                IconButton(onClick = onToggle3D) {
                    Text(if (is3D) "3D" else "2D", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            IconButton(onClick = onRefresh, enabled = !busy) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, contentDescription = "Refresh map")
            }
        }
    }
}

/** Loaded map's name over the map; tapping it lists the other saved maps. */
@Composable
private fun FloorPicker(
    floorMaps: List<FloorMap>,
    currentFloorFlag: Int,
    enabled: Boolean,
    onFloorSwitch: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = floorMaps.find { it.mapFlag == currentFloorFlag }
    Box {
        Surface(
            onClick = { expanded = true },
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.widthIn(max = 220.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    current?.name ?: "Choose map",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Switch map")
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            floorMaps.forEach { floor ->
                val selected = floor.mapFlag == currentFloorFlag
                DropdownMenuItem(
                    text = { Text(floor.name) },
                    leadingIcon = {
                        if (selected) Icon(Icons.Default.Check, contentDescription = "Loaded")
                        else Spacer(Modifier.size(24.dp))
                    },
                    onClick = {
                        expanded = false
                        if (!selected) onFloorSwitch(floor.mapFlag)
                    },
                )
            }
        }
    }
}

@Composable
private fun SessionRoomsBadge(roomNames: List<String>, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.widthIn(max = 220.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PulsingDot(MaterialTheme.colorScheme.onPrimary)
            Text(
                text = "Cleaning ${roomNames.joinToString(", ")}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// Stylised, not to scale: tall enough that walls read as walls instead of thin borders.
private const val WALL_HEIGHT_CELLS = 7f
// Degrees of tilt per screen pixel two fingers are dragged vertically; a full-screen drag is about 70°.
private const val TILT_DEGREES_PER_PX = 0.05f

private fun DrawScope.drawMapLayer(image: ImageBitmap, view: MapView, height: Float, quality: FilterQuality) {
    withTransform({ transform(view.layerMatrix(height)) }) {
        val size = IntSize(image.width, image.height)
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = size,
            dstOffset = IntOffset.Zero,
            dstSize = size,
            filterQuality = quality,
        )
    }
}

private val MIN_LABEL_WIDTH = 36.dp

/** The widest a name may be: the whole view when the room's width is unknown, else its room's, at least [minPx]. */
internal fun labelTextWidth(spanKnown: Boolean, roomPx: Float, minPx: Int, viewPx: Int): Int =
    if (!spanKnown) viewPx else roomPx.toInt().coerceAtLeast(minPx).coerceAtMost(viewPx)

private val LABEL_PILL_FLAT = Color.White.copy(alpha = 0.8f)
private val LABEL_PILL_3D = Color.Black.copy(alpha = 0.6f)

@Composable
internal fun VacuumMapImage(
    map: ParsedMap,
    selectedRoomIds: List<Int>,
    onRoomTap: (Int) -> Unit,
    onObstacleTap: (MapObstacle) -> Unit,
    is3D: Boolean,
    yawDegrees: Float,
    onYawBy: (Float) -> Unit,
    tiltDegrees: Float,
    onTiltBy: (Float) -> Unit,
    modifier: Modifier = Modifier,
    viewportScope: Any? = null,
    providedMapViewport: LiveMapViewport? = null,
    faintRoute: Boolean = false,
) {
    // Drawn larger than the grid so a zoomed-in view stays crisp; every length below that is measured
    // in the layers' own pixels (wall height, label lift) is in cells times this.
    val scale = remember(map) { supersampleFor(map) }
    // Compare the grid once per snapshot and share the same key across all dependent layers.
    val snapshotKey = remember(map) { map.floorKey() }
    val floorKey = remember(snapshotKey) { snapshotKey }
    val floorShapes = remember(floorKey) { map.floorPlanShapes() }
    val (bitmap, overlayBitmap) = rememberMapLayers(map, scale, floorKey, floorShapes)
    val darkMap = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val walls = rememberWallBitmaps(map, scale, floorKey, enabled = is3D)
    val selectionBitmap = rememberSelectionBitmap(map, selectedRoomIds, scale, floorKey)
    val wallHeight = WALL_HEIGHT_CELLS * scale
    val labelRooms = remember(floorKey) { map.rooms.filter { it.labelNormX != null && it.labelNormY != null && it.id !in map.erasedRoomIds } }
    val textMeasurer = rememberTextMeasurer()
    // Labels follow the scheme rather than being a fixed black scrim: over a light map a dark
    // scrim reads as a scattering of heavy blobs and dominates the surface it sits on.
    val labelStyle = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF0E1A26),
    )
    val selectedBgColor = MaterialTheme.colorScheme.primary
    // In dark mode `primary` is a bright cyan, so white-on-primary would be unreadable.
    val selectedLabelStyle = labelStyle.copy(color = MaterialTheme.colorScheme.onPrimary)
    val roomIcons = rememberRoomIconPainters()
    val currentOnRoomTap by rememberUpdatedState(onRoomTap)
    val currentOnObstacleTap by rememberUpdatedState(onObstacleTap)
    // Where the names were last drawn; filled while drawing, read by the tap handler.
    val labelHits = remember { mutableListOf<RoomLabelHit>() }
    val currentYaw by rememberUpdatedState(yawDegrees)
    val currentOnYawBy by rememberUpdatedState(onYawBy)
    val currentTilt by rememberUpdatedState(tiltDegrees)
    val currentOnTiltBy by rememberUpdatedState(onTiltBy)

    // The view is framed on the floor plan, once per map identity: a live update replaces the map object every
    // few seconds, and a plan that is still growing must not re-centre and rescale under the user's fingers.
    val identity = map.viewportIdentity(viewportScope)
    val bounds = remember(identity) { map.contentBoundsNorm() }
    val mapViewport = providedMapViewport ?: remember { LiveMapViewport() }
    LaunchedEffect(identity, is3D) { mapViewport.frameIfNeeded(identity to is3D) }
    // The gesture handlers outlive a live update, so they read the current map and view, not the ones they started with.
    val currentMap by rememberUpdatedState(map)
    val currentBitmap by rememberUpdatedState(bitmap)

    fun viewFor(width: Float, height: Float): MapView {
        // Fitted as if looking straight down, so the plan keeps its size as the camera is tilted
        // instead of shrinking and growing under the fingers.
        val fit = fitScale(
            width, height,
            bounds.width * bitmap.width, bounds.height * bitmap.height,
            currentYaw, squash = 1f, freeTurning = is3D,
        ) * (if (is3D) 1.1f else 1f)
        return framedView(
            canvasW = width,
            canvasH = height,
            centerX = (bounds.left + bounds.right) / 2f * bitmap.width,
            centerY = (bounds.top + bounds.bottom) / 2f * bitmap.height,
            fit = fit,
            zoom = mapViewport.zoom,
            pan = mapViewport.pan,
            yawDegrees = currentYaw,
            squash = if (is3D) squashForTilt(currentTilt) else 1f,
        )
    }
    val currentViewFor by rememberUpdatedState(::viewFor)
    val drawn = remember { DrawnView() }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val obstacleIcons = rememberObstacleIcons()
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onMouseWheelZoom(identity, is3D) { cursor, factor, view ->
                    // The pinch zoom below, driven by the wheel about the cursor.
                    val fit = drawn.forHitTest { currentViewFor(view.width, view.height) }.k / mapViewport.zoom
                    mapViewport.zoomAbout(cursor, factor, Offset.Zero, view, fit)
                }
                .pointerInput(identity, is3D) {
                    // Pinch zooms about the fingers. In 3D the model behaves like a maps app's 3D
                    // view: one finger moves it, a two-finger twist turns it to any heading, and two
                    // fingers dragged up or down together tip the camera. The flat map keeps the
                    // heading chosen with the rotate button, and two fingers pan it.
                    detectMapGestures { centroid, panChange, zoomChange, rotation, fingers ->
                        val tilting = is3D && isTiltDrag(fingers, panChange, zoomChange, rotation)
                        val view = size.toSize()
                        // The pan is kept in units of the framed view; zoomAbout works in pixels and converts back.
                        val fit = drawn.forHitTest { currentViewFor(view.width, view.height) }.k / mapViewport.zoom
                        mapViewport.zoomAbout(centroid, zoomChange, if (tilting) Offset.Zero else panChange, view, fit)
                        if (is3D && rotation != 0f) currentOnYawBy(rotation)
                        // Dragging up tips the camera toward the horizon, as in a maps app.
                        if (tilting && panChange.y != 0f) currentOnTiltBy(-panChange.y * TILT_DEGREES_PER_PX)
                    }
                }
                .pointerInput(identity, is3D) {
                    detectTapGestures(
                        // Double tap returns to the framed view; the heading is left as it is.
                        onDoubleTap = { mapViewport.reset() },
                        onTap = { tap ->
                            // An obstacle dot is small, so a tap near one opens it before any room.
                            val tapView = drawn.forHitTest { currentViewFor(size.width.toFloat(), size.height.toFloat()) }
                            currentMap.obstacleAt(tap, tapView, currentBitmap.width / currentMap.width.toFloat(), 20.dp.toPx())
                                ?.let { currentOnObstacleTap(it); return@detectTapGestures }
                            // The same transform that drew the map, run backwards, so a tap lands on
                            // the room under the finger at any heading, zoom or tilt.
                            roomAtLabel(tap, labelHits)?.let { currentOnRoomTap(it); return@detectTapGestures }
                            currentMap.roomIdAtTap(tapView, tap, currentBitmap.width, currentBitmap.height)
                                ?.let { currentOnRoomTap(it) }
                        },
                    )
                },
        ) {
            val view = viewFor(size.width, size.height)
            drawn.view = view
            // Magnified past 2 screen pixels per layer pixel, nearest-neighbour keeps edges crisp
            // where smoothing would blur them; so does a flat quarter-turn, which maps pixels 1:1.
            // Zoomed out, where many pixels share one on screen, smoothing avoids shimmer.
            val flatQuarterTurn = !is3D && yawDegrees % 90f == 0f
            val quality = if ((flatQuarterTurn && view.k >= 0.95f) || view.k >= 2f) FilterQuality.None else FilterQuality.Low
            drawMapLayer(bitmap, view, 0f, quality)
            // A selected room is tinted over the floor, and the path goes over the tint, so the
            // choice reads at a glance without hiding where the robot has been.
            selectionBitmap?.let { drawMapLayer(it, view, 0f, quality) }
            drawFloorPlanStrokes(floorShapes, view, scale)
            if (overlayBitmap != null) drawMapLayer(overlayBitmap, view, 0f, quality)
            drawRouteAndMarkers(map, view, scale, darkMap, faintRoute)
            if (is3D && walls != null) {
                val (wallSide, wallTop) = walls
                // Walls rise by stacking the wall layer at climbing heights, then capping it with the
                // lighter top. Each layer goes through the same transform as the floor, so the
                // extrusion lines up at every heading.
                val steps = (wallHeight * view.k * view.lift / 1.5f).toInt().coerceIn(2, 30)
                for (i in 1..steps) drawMapLayer(wallSide, view, wallHeight * i / steps, quality)
                drawMapLayer(wallTop, view, wallHeight, quality)
            }

            // Under the labels, so a name is never hidden by a badge. A tap still opens the obstacle first.
            drawObstacles(map, view, bitmap.width / map.width.toFloat(), obstacleIcons)

            // Labels are drawn outside the zoom transform so they stay a constant, legible size
            // instead of growing to 8x with the map. Selected rooms carry their cleaning order,
            // so selection reads without relying on the highlight colour alone.
            labelHits.clear()
            for (room in labelRooms) {
                val normX = room.labelNormX ?: continue
                val normY = room.labelNormY ?: continue
                val at = view.toScreen(
                    normX * bitmap.width,
                    normY * bitmap.height,
                    height = if (is3D) wallHeight * 0.5f else 0f,
                )
                val cx = at.x
                val cy = at.y
                if (cx < 0f || cx > size.width || cy < 0f || cy > size.height) continue
                val order = selectedRoomIds.indexOf(room.id)
                val selected = order >= 0
                val text = if (selected) "${order + 1} · ${room.name}" else room.name
                // Dark names on a light pill over the flat map; white names on a dark pill over the black 3D walls.
                val style = when {
                    selected -> selectedLabelStyle
                    is3D -> labelStyle.copy(color = Color.White)
                    else -> labelStyle
                }
                // Each name has a round badge with its room type in front, as in the Roborock app. A room the
                // robot's room table has no entry for shows the badge alone. A selected room keeps its numbered pill.
                val badge = if (selected) 0f else 16.dp.toPx()
                val badgeGap = if (selected) 0f else 3.dp.toPx()
                val unnamed = !(room.inRoomTable || room.name != "Room ${room.id}") && !selected
                val padX = 6.dp.toPx()
                val padY = 3.dp.toPx()
                val edge = 4.dp.toPx()
                // A name is shortened to fit inside its room, so it never runs out over the black between rooms,
                // and never wider than the view so it is not cut off at the screen edge.
                val yawRad = view.yawDegrees * (PI / 180.0)
                val spanCells = abs(cos(yawRad)) * (room.labelSpanCells ?: 0) + abs(sin(yawRad)) * (room.labelSpanCellsY ?: room.labelSpanCells ?: 0)
                val roomWidthPx = spanCells.toFloat() * view.k * scale
                val viewRoom = (size.width - 2 * (padX + edge) - badge - badgeGap).toInt().coerceAtLeast(1)
                // A room with no known width (a B01 map) gets the whole view; the others are fitted to their room.
                val textRoom = labelTextWidth(room.labelSpanCells != null, roomWidthPx - badge - badgeGap, MIN_LABEL_WIDTH.roundToPx(), viewRoom)
                val measured = textMeasurer.measure(
                    text, style,
                    overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
                    constraints = Constraints(maxWidth = textRoom),
                )
                val tw = if (unnamed) 0f else measured.size.width.toFloat()
                val th = measured.size.height.toFloat()
                val total = if (selected) tw else badge + (if (unnamed) 0f else badgeGap + tw)
                val rowH = maxOf(th, badge)
                val pillW = total + padX * 2
                val pillH = rowH + padY * 2
                // The label stays inside the view: a name near the edge slides in instead of being cut off.
                val lx = if (size.width > pillW + 2 * edge) cx.coerceIn(pillW / 2 + edge, size.width - pillW / 2 - edge) else cx
                val ly = if (size.height > pillH + 2 * edge) cy.coerceIn(pillH / 2 + edge, size.height - pillH / 2 - edge) else cy
                val pillTopLeft = Offset(lx - pillW / 2, ly - pillH / 2)
                // A backing behind every name keeps it readable where it reaches past its room onto the black.
                if (!unnamed) {
                    drawRoundRect(
                        color = when {
                            selected -> selectedBgColor
                            is3D -> LABEL_PILL_3D
                            else -> LABEL_PILL_FLAT
                        },
                        topLeft = pillTopLeft,
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(pillH / 2),
                    )
                }
                labelHits += RoomLabelHit(room.id, Rect(pillTopLeft, Size(pillW, pillH)))
                val left = lx - total / 2
                if (!selected) {
                    val centre = Offset(left + badge / 2, ly)
                    drawCircle(color = Color(0xFF14202B), radius = badge / 2, center = centre)
                    val glyph = badge * 0.6f
                    withTransform({ translate(left = centre.x - glyph / 2, top = centre.y - glyph / 2) }) {
                        with(roomIcons.forTag(room.tag)) {
                            draw(size = Size(glyph, glyph), colorFilter = ColorFilter.tint(Color.White))
                        }
                    }
                }
                // Drawn from the measured layout, so a name near the screen edge is not re-wrapped to fit.
                if (!unnamed) drawText(measured, topLeft = Offset(left + badge + badgeGap, ly - th / 2))
            }
        }

        // Zoom is shown relative to the framed view, which is the resting state. It sits at the bottom
        // centre because the floor switcher and the session rooms badge use the top left.
        if (mapViewport.zoom > 1.05f) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                color = Color.Black.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    "${(mapViewport.zoom * 100).toInt()}%",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }

    }
}

@Composable
private fun MapEmptyState(busy: Boolean, onLoadMap: () -> Unit, onRecover: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.Map, null, Modifier.size(48.dp), Color.White.copy(alpha = 0.8f))
        Spacer(Modifier.height(16.dp))
        Text("No map loaded", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text("Load the latest map from your robot.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
        Spacer(Modifier.height(20.dp))
        Button(onClick = onLoadMap, enabled = !busy) {
            Icon(Icons.Default.Refresh, null)
            Spacer(Modifier.width(8.dp))
            Text(if (busy) "Loading…" else "Load map")
        }
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onRecover, enabled = !busy) {
            Text("Saved maps", color = Color.White)
        }
    }
}


@Composable
private fun StatusBar(
    status: VacuumStatus,
    cleanProgress: CleanProgress,
    lastCleanArea: Long?,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // clean_area is reported in mm²; show m² with one decimal.
    val area = lastCleanArea?.let { mm2 ->
        val tenths = mm2 / 100_000
        "${tenths / 10}.${tenths % 10} m²"
    }
    val time = status.cleanTime?.takeIf { it > 0 }?.let { s ->
        val m = s / 60
        if (m < 60) "${m}m" else "${m / 60}h ${m % 60}m"
    }

    val errorCode = status.errorCode ?: 0
    val drying = status.dryStatus == 1 || status.state == VacuumStateCodes.DRYING_MOP
    val active = drying || isBusyState(status.state)
    // The robot's own error is the most important thing it can tell you, so it replaces the state
    // label in place rather than only living in the app-wide banner.
    val headline = when {
        errorCode != 0 -> VacuumErrorCodes.describe(errorCode)
        drying -> dryingLabel(status.remainingDryTimeSec)
        else -> stateLabel(status.state)
    }
    val headlineColor = when {
        errorCode != 0 -> MaterialTheme.colorScheme.error
        drying -> MaterialTheme.colorScheme.tertiary
        active -> stateTint(status.state)
        else -> MaterialTheme.colorScheme.onSurface
    }

    val cleaningNow = status.state in CLEANING_STATES
    val detail = buildList {
        if (area != null) add(if (cleaningNow) "$area so far" else "$area last clean")
        if (time != null) add(time)
    }.joinToString(" · ").ifEmpty { "No cleaning recorded yet" }

    val charging = status.chargeStatus == 1 || status.state == VacuumStateCodes.CHARGING
    val battery = status.battery
    val batteryIcon = when {
        charging -> Icons.Default.BatteryChargingFull
        battery == null -> Icons.AutoMirrored.Filled.BatteryUnknown
        battery >= 95 -> Icons.Default.BatteryFull
        battery >= 80 -> Icons.Default.Battery6Bar
        battery >= 65 -> Icons.Default.Battery5Bar
        battery >= 50 -> Icons.Default.Battery4Bar
        battery >= 35 -> Icons.Default.Battery3Bar
        battery >= 20 -> Icons.Default.Battery2Bar
        else -> Icons.Default.Battery1Bar
    }

    Surface(
        onClick = onHistory,
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        errorCode != 0 -> Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        active -> PulsingDot(headlineColor)
                    }
                    Text(
                        headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = headlineColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CleaningProgressBar(
                    progress = cleanProgress,
                    elapsedLabel = time,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    batteryIcon,
                    contentDescription = if (charging) "Battery, charging" else "Battery",
                    modifier = Modifier.size(20.dp),
                    tint = batteryColor(battery),
                )
                Text(
                    battery?.let { "$it%" } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}


/** What the control band and the side rail do; one set, so the two cannot diverge. */
private class ControlActions(
    val onClean: () -> Unit,
    val onCleanRooms: () -> Unit,
    val onClearSelection: () -> Unit,
    val onPause: () -> Unit,
    val onResume: () -> Unit,
    val onStop: () -> Unit,
    val onDock: () -> Unit,
    val onCleaningMode: () -> Unit,
    val onMore: () -> Unit,
)

private class PrimaryAction(val label: String, val icon: ImageVector, val run: () -> Unit)

/** One prominent button per view: its label and target follow the robot's state. */
private fun primaryAction(status: VacuumStatus, selectedRoomCount: Int, actions: ControlActions): PrimaryAction = when {
    status.state in CLEANING_STATES -> PrimaryAction("Pause", Icons.Default.Pause, actions.onPause)
    selectedRoomCount > 0 -> PrimaryAction("Clean rooms", Icons.Default.PlayArrow, actions.onCleanRooms)
    status.state == VacuumStateCodes.PAUSED -> PrimaryAction("Resume", Icons.Default.PlayArrow, actions.onResume)
    else -> PrimaryAction("Clean", Icons.Default.PlayArrow, actions.onClean)
}

/** The cleaning mode chip and, once rooms are tapped on the map, the selection that retargets Clean. */
@Composable
private fun ControlChips(status: VacuumStatus, selectedRoomCount: Int, actions: ControlActions, showModeChip: Boolean, modifier: Modifier = Modifier) {
    if (!showModeChip && selectedRoomCount == 0) return
    val mopping = (status.waterBoxCustomMode ?: WaterBoxMode.OFF) != WaterBoxMode.OFF
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showModeChip) {
            AssistChip(
                onClick = actions.onCleaningMode,
                label = {
                    Text(
                        when {
                            status.cleanSequenceType == 1 -> "Vac → Mop"
                            isSmartModeSet(status.fanPower, status.waterBoxCustomMode, null) -> CleanPlan.SMART.label
                            isCustomizeModeSet(status.fanPower, status.waterBoxCustomMode, null) -> CleanPlan.PER_ROOM.label
                            mopping && status.fanPower == VacuumFanPower.OFF -> "Mop"
                            mopping -> "Vac & Mop"
                            else -> "Vacuum"
                        }
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                },
            )
        }
        // Tapping rooms on the map used to have no visible consequence. The selection now
        // surfaces here and retargets the primary action.
        if (selectedRoomCount > 0) {
            InputChip(
                selected = true,
                onClick = actions.onClearSelection,
                label = {
                    Text(if (selectedRoomCount == 1) "1 room" else "$selectedRoomCount rooms")
                },
                trailingIcon = {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear room selection",
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun ControlBar(
    status: VacuumStatus,
    busy: Boolean,
    selectedRoomCount: Int,
    actions: ControlActions,
    modifier: Modifier = Modifier,
    showModeChip: Boolean = true,
    showMore: Boolean = true,
) {
    val isCleaning = status.state in CLEANING_STATES
    val isPaused = status.state == VacuumStateCodes.PAUSED
    val primary = primaryAction(status, selectedRoomCount, actions)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ControlChips(status, selectedRoomCount, actions, showModeChip)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = primary.run,
                enabled = !busy,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Icon(primary.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    primary.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isCleaning || isPaused || (status.inCleaning ?: 0) != 0) {
                FilledTonalIconButton(
                    onClick = actions.onStop,
                    enabled = !busy,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop cleaning", modifier = Modifier.size(24.dp))
                }
            }
            FilledTonalIconButton(
                onClick = actions.onDock,
                enabled = !busy,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(Icons.Default.Home, contentDescription = "Return to dock", modifier = Modifier.size(24.dp))
            }
            if (showMore) {
                FilledTonalIconButton(onClick = actions.onMore, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.MoreHoriz, contentDescription = "More actions", modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/**
 * [ControlBar] as a side rail (iPhone Duo's outer display): back and settings at the top, then the cleaning
 * mode, dock and more, and a tall Clean pill at the bottom under the thumb.
 */
@Composable
private fun ColumnScope.ControlRail(
    status: VacuumStatus,
    busy: Boolean,
    selectedRoomCount: Int,
    actions: ControlActions,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
    // A job paused on the dock (recharging mid-clean) still has in_cleaning set and needs Stop too.
    val active = status.state in CLEANING_STATES || status.state == VacuumStateCodes.PAUSED || (status.inCleaning ?: 0) != 0
    val primary = primaryAction(status, selectedRoomCount, actions)
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
    }
    IconButton(onClick = onSettings) {
        Icon(Icons.Default.Settings, contentDescription = "Settings")
    }
    Spacer(Modifier.weight(1f))
    FilledTonalIconButton(onClick = actions.onCleaningMode, modifier = Modifier.size(56.dp)) {
        Icon(Icons.Default.Tune, contentDescription = "Cleaning mode", modifier = Modifier.size(24.dp))
    }
    if (active) {
        FilledTonalIconButton(onClick = actions.onStop, enabled = !busy, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.Stop, contentDescription = "Stop cleaning", modifier = Modifier.size(24.dp))
        }
    }
    FilledTonalIconButton(onClick = actions.onDock, enabled = !busy, modifier = Modifier.size(56.dp)) {
        Icon(Icons.Default.Home, contentDescription = "Return to dock", modifier = Modifier.size(24.dp))
    }
    FilledTonalIconButton(onClick = actions.onMore, modifier = Modifier.size(56.dp)) {
        Icon(Icons.Default.MoreHoriz, contentDescription = "More actions", modifier = Modifier.size(24.dp))
    }
    Button(
        onClick = primary.run,
        enabled = !busy,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 16.dp),
        modifier = Modifier.padding(top = 4.dp).width(68.dp).heightIn(min = 120.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(primary.icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(primary.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

/** The cleaning modes the two-pane overview offers as chips; [tab] is the Cleaning mode panel's tab. */
private enum class ModeChip(val label: String, val tab: Int) {
    VAC_MOP("Vac & Mop", 0),
    VACUUM("Vacuum", 2),
    MOP("Mop", 1),
    VAC_THEN_MOP("Vac → Mop", 3),
    SMART("SmartPlan", -1),
}

private fun modeChipsFor(smartPlan: Boolean, vacuumThenMop: Boolean): List<ModeChip> = buildList {
    add(ModeChip.VAC_MOP)
    add(ModeChip.VACUUM)
    add(ModeChip.MOP)
    if (vacuumThenMop) add(ModeChip.VAC_THEN_MOP)
    if (smartPlan) add(ModeChip.SMART)
}

/** The chip for the robot's current mode; none for per-room settings, which have no chip. */
internal fun selectedModeChipName(fanPower: Int?, waterMode: Int?, route: Int?, sequenceType: Int?): String? =
    selectedModeChip(fanPower, waterMode, route, sequenceType)?.name

private fun selectedModeChip(fanPower: Int?, waterMode: Int?, route: Int?, sequenceType: Int?): ModeChip? = when {
    isSmartModeSet(fanPower, waterMode, route) -> ModeChip.SMART
    isCustomizeModeSet(fanPower, waterMode, route) -> null
    sequenceType == 1 -> ModeChip.VAC_THEN_MOP
    (waterMode ?: WaterBoxMode.OFF) == WaterBoxMode.OFF -> ModeChip.VACUUM
    fanPower == VacuumFanPower.OFF -> ModeChip.MOP
    else -> ModeChip.VAC_MOP
}

/** The side pane's home on wide windows: status, cleaning mode and dock at a glance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusOverview(
    status: VacuumStatus,
    cleanProgress: CleanProgress,
    lastCleanArea: Long?,
    busy: Boolean,
    onHistory: () -> Unit,
    /** Null when settings is in the side rail instead. */
    onSettings: (() -> Unit)?,
    modeChips: List<ModeChip>,
    selectedChip: ModeChip?,
    onChip: (ModeChip) -> Unit,
    onModeDetails: () -> Unit,
    dockKnown: Boolean,
    dock: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.duo_status), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (onSettings != null) {
                IconButton(onClick = onSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            } else {
                // Keeps the header as tall as with the gear.
                Spacer(Modifier.size(48.dp))
            }
        }
        StatusBar(status = status, cleanProgress = cleanProgress, lastCleanArea = lastCleanArea, onHistory = onHistory, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.duo_cleaning_mode),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onModeDetails) {
                Icon(Icons.Default.Tune, contentDescription = stringResource(Res.string.duo_cleaning_mode_more))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            modeChips.forEach { chip ->
                FilterChip(selected = chip == selectedChip, onClick = { onChip(chip) }, enabled = !busy, label = { Text(chip.label) })
            }
        }
        if (dockKnown) {
            Text(
                stringResource(Res.string.duo_dock),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
            dock()
        }
    }
}

/**
 * The Rooms panel in the wide-window side pane: the picked rooms as an ordered list (drag the handle
 * to reorder), the others as chips that add a room at the end, and Clean for the lot.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomsPaneContent(
    rooms: List<ParsedMapRoom>,
    selectedRoomIds: List<Int>,
    busy: Boolean,
    summary: (Int) -> String,
    onReorder: (List<Int>) -> Unit,
    onRoomToggle: (Int) -> Unit,
    onRoomSettings: () -> Unit,
    onCleanRooms: () -> Unit,
    onLoadMap: () -> Unit,
    onDefaultOrder: () -> Unit,
) {
    val names = remember(rooms) { rooms.associate { it.id to it.name } }
    val currentOrder by rememberUpdatedState(selectedRoomIds)
    var draggingId by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableFloatStateOf(1f) }
    fun move(roomId: Int, by: Int) {
        val order = currentOrder.toMutableList()
        val from = order.indexOf(roomId)
        val to = from + by
        if (from < 0 || to !in order.indices) return
        order.add(to, order.removeAt(from))
        onReorder(order)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(), enabled = draggingId == null),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (rooms.isEmpty()) {
                Text("Load the map first to discover your rooms.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onLoadMap, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Load map")
                }
                return@Column
            }
            Text(
                if (selectedRoomIds.isEmpty()) stringResource(Res.string.duo_rooms_hint_none)
                else stringResource(Res.string.duo_rooms_hint, selectedRoomIds.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                selectedRoomIds.forEachIndexed { index, roomId ->
                    key(roomId) {
                        val name = names[roomId] ?: "Room $roomId"
                        val dragging = draggingId == roomId
                        val moveUp = stringResource(Res.string.duo_move_up)
                        val moveDown = stringResource(Res.string.duo_move_down)
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = if (dragging) 6.dp else 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { rowHeight = it.size.height.toFloat() }
                                .zIndex(if (dragging) 1f else 0f)
                                .graphicsLayer { translationY = if (dragging) dragOffset else 0f }
                                .semantics {
                                    customActions = listOf(
                                        CustomAccessibilityAction(moveUp) { move(roomId, -1); true },
                                        CustomAccessibilityAction(moveDown) { move(roomId, 1); true },
                                    )
                                },
                        ) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.DragIndicator,
                                    contentDescription = stringResource(Res.string.duo_reorder, name),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .padding(8.dp)
                                        .pointerInput(roomId) {
                                            detectDragGestures(
                                                onDragStart = { draggingId = roomId; dragOffset = 0f },
                                                onDragEnd = { draggingId = null; dragOffset = 0f },
                                                onDragCancel = { draggingId = null; dragOffset = 0f },
                                            ) { change, amount ->
                                                change.consume()
                                                dragOffset += amount.y
                                                // A row and its gap past the middle of the next one: swap with it.
                                                val step = rowHeight + 8.dp.toPx()
                                                if (dragOffset > step / 2 && currentOrder.last() != roomId) {
                                                    move(roomId, 1); dragOffset -= step
                                                } else if (dragOffset < -step / 2 && currentOrder.first() != roomId) {
                                                    move(roomId, -1); dragOffset += step
                                                }
                                            }
                                        },
                                )
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                                    }
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(summary(roomId), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = onRoomSettings, enabled = !busy) {
                                    Icon(Icons.Default.Tune, contentDescription = stringResource(Res.string.duo_room_settings, name))
                                }
                                IconButton(onClick = { onRoomToggle(roomId) }, enabled = !busy) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove $name")
                                }
                            }
                        }
                    }
                }
            }
            val others = rooms.filter { it.id !in selectedRoomIds }
            if (others.isNotEmpty()) {
                Text(stringResource(Res.string.duo_other_rooms), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    others.forEach { room ->
                        FilterChip(selected = false, onClick = { onRoomToggle(room.id) }, enabled = !busy, label = { Text(room.name) })
                    }
                }
            }
            TextButton(onClick = onDefaultOrder, enabled = !busy) {
                Text("Default cleaning order")
            }
        }
        Button(
            onClick = onCleanRooms,
            enabled = !busy && selectedRoomIds.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).height(56.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Icon(Icons.Default.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (selectedRoomIds.size == 1) stringResource(Res.string.duo_clean_one_room)
                else stringResource(Res.string.duo_clean_rooms, selectedRoomIds.size),
            )
        }
    }
}

/**
 * Laptop pose (iPhone Duo or an Android foldable bent along a horizontal fold): what to watch on the
 * top half, the camera on robots that have one, otherwise the live map. The bottom half drives the
 * robot. The halves meet at the fold, so nothing interactive sits on it.
 */
@Composable
private fun TabletopLayout(
    title: String,
    battery: Int?,
    busy: Boolean,
    cameraAvailable: Boolean,
    camera: @Composable (onClose: () -> Unit) -> Unit,
    map: @Composable (Modifier) -> Unit,
    thumbnail: @Composable (Modifier) -> Unit,
    onBack: () -> Unit,
    onMove: (Double, Double) -> Unit,
    onStop: () -> Unit,
    onPinGo: () -> Unit,
    onDock: () -> Unit,
) {
    var showCamera by rememberSaveable { mutableStateOf(cameraAvailable) }
    SplitAtFold(
        modifier = Modifier.fillMaxSize(),
        top = {
            Column(
                Modifier.fillMaxSize()
                    .background(MAP_HERO_BACKGROUND)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back", tint = Color.White)
                    }
                    PulsingDot(MaterialTheme.colorScheme.error)
                    Text(
                        stringResource(Res.string.duo_live, title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (cameraAvailable) {
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = showCamera,
                                onClick = { showCamera = true },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                icon = { Icon(Icons.Default.Videocam, null, Modifier.size(18.dp)) },
                            ) { Text(stringResource(Res.string.duo_camera)) }
                            SegmentedButton(
                                selected = !showCamera,
                                onClick = { showCamera = false },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                icon = { Icon(Icons.Default.Map, null, Modifier.size(18.dp)) },
                            ) { Text(stringResource(Res.string.duo_map)) }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (cameraAvailable && showCamera) {
                        camera { showCamera = false }
                        thumbnail(Modifier.align(Alignment.BottomEnd).padding(12.dp).size(width = 160.dp, height = 120.dp).clip(MaterialTheme.shapes.medium))
                    } else {
                        map(Modifier.fillMaxSize())
                    }
                }
            }
        },
        bottom = {
            Row(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RemotePad(onMove = onMove, onStop = onStop)
                Spacer(Modifier.weight(1f))
                Column(Modifier.widthIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(Res.string.duo_remote_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onPinGo, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.extraLarge) {
                        Icon(Icons.Default.Place, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.duo_pin_go))
                    }
                    OutlinedButton(onClick = onDock, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.extraLarge) {
                        Icon(Icons.Default.Home, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.duo_back_to_dock))
                    }
                    battery?.let {
                        Text(stringResource(Res.string.duo_battery, it), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
    )
}


private enum class MoreAction { ROOMS, ZONES, PIN_GO, REMOTE, SCHEDULE, CAMERA, DOCK, HISTORY, MAPS, EDIT_MAP, ROUTINES, FIND_PET }

@Composable
private fun MoreActionsSheetContent(cameraAvailable: Boolean, showFindPet: Boolean, onAction: (MoreAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Scrolls on short screens where the half-expanded sheet can't show every row.
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!LocalWindowLayout.current.twoPane) Text(
            "More actions",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoreActionItem(Modifier.weight(1f), Icons.Default.GridView, "Rooms", MaterialTheme.colorScheme.primary) { onAction(MoreAction.ROOMS) }
            MoreActionItem(Modifier.weight(1f), Icons.Default.SelectAll, "Zone clean", AppColors.AccentIndigo) { onAction(MoreAction.ZONES) }
            MoreActionItem(Modifier.weight(1f), Icons.Default.Place, "Pin & Go", AppColors.AccentPurple) { onAction(MoreAction.PIN_GO) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoreActionItem(Modifier.weight(1f), Icons.Default.Gamepad, "Remote", AppColors.AccentCyan) { onAction(MoreAction.REMOTE) }
            MoreActionItem(Modifier.weight(1f), Icons.Default.Schedule, "Schedule", AppColors.Water) { onAction(MoreAction.SCHEDULE) }
            MoreActionItem(Modifier.weight(1f), Icons.Default.Edit, "Edit map", AppColors.AccentRed) { onAction(MoreAction.EDIT_MAP) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoreActionItem(Modifier.weight(1f), Icons.Default.Dock, "Dock & care", AppColors.Good) { onAction(MoreAction.DOCK) }
            MoreActionItem(Modifier.weight(1f), Icons.Default.History, "History", MaterialTheme.colorScheme.tertiary) { onAction(MoreAction.HISTORY) }
            MoreActionItem(Modifier.weight(1f), Icons.Default.Map, "Maps", AppColors.Warn) { onAction(MoreAction.MAPS) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoreActionItem(Modifier.weight(1f), Icons.AutoMirrored.Filled.PlaylistPlay, "Routines", MaterialTheme.colorScheme.secondary) { onAction(MoreAction.ROUTINES) }
            if (cameraAvailable) {
                MoreActionItem(Modifier.weight(1f), Icons.Default.Videocam, "Video (experimental)", AppColors.AccentCyan) { onAction(MoreAction.CAMERA) }
            }
            if (showFindPet) {
                MoreActionItem(Modifier.weight(1f), Icons.Default.Pets, "Find my pet", AppColors.AccentYellow) { onAction(MoreAction.FIND_PET) }
            } else {
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Routines made in the official app. local_roborock_server stores and runs them; the app only lists and starts them. */
@Composable
private fun RoutinesSheetContent(
    state: RoutinesState,
    busy: Boolean,
    onRun: (Scene) -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Routines", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Routines saved in the Roborock app, kept by your server. Running one that is already going stops it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (state) {
            RoutinesState.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is RoutinesState.Failed -> {
                Text(state.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
            }
            is RoutinesState.Loaded -> if (state.routines.isEmpty()) {
                Text(
                    "No routines for this robot. Routines are made in the Roborock app; once the server has them they show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                state.routines.forEach { scene ->
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                scene.name,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            FilledTonalButton(onClick = { onRun(scene) }, enabled = !busy) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreActionItem(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(shape = CircleShape, color = iconTint.copy(alpha = 0.15f), modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = iconTint)
                }
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CleaningModeSheetContent(
    currentFanPower: Int?,
    currentWaterMode: Int?,
    currentRoute: Int?,
    currentSequenceType: Int?,
    cleaningCount: Int,
    busy: Boolean,
    supportsSmartPlan: Boolean,
    supportsVacuumThenMop: Boolean,
    supportsCleanEfficiency: Boolean,
    supportsDeepRoute: Boolean,
    rooms: List<ParsedMapRoom>,
    roomCleanModes: List<RoomCleanMode>,
    roomModesLoaded: Boolean?,
    error: String?,
    onPlanSelected: (CleanPlan) -> Unit,
    onModeSelected: (Int) -> Unit,
    onSaveRoomModes: (List<RoomCleanMode>) -> Unit,
    onFanPowerSelected: (Int) -> Unit,
    onWaterModeSelected: (Int) -> Unit,
    onRouteSelected: (Int) -> Unit,
    onCountChange: (Int) -> Unit,
) {
    val selectedTab = when {
        currentSequenceType == 1 -> 3
        (currentWaterMode ?: WaterBoxMode.OFF) == WaterBoxMode.OFF -> 2
        currentFanPower == VacuumFanPower.OFF -> 1
        else -> 0
    }
    // SmartPlan owns suction, water and route; the robot rejects manual changes until it is left.
    val smart = isSmartModeSet(currentFanPower, currentWaterMode, currentRoute)
    // Per-room settings report their own codes for all three as well.
    val perRoom = isCustomizeModeSet(currentFanPower, currentWaterMode, currentRoute)
    val plan = when {
        smart -> CleanPlan.SMART
        perRoom -> CleanPlan.PER_ROOM
        else -> CleanPlan.MANUAL
    }
    val plans = buildList {
        if (supportsSmartPlan || smart) add(CleanPlan.SMART)
        add(CleanPlan.MANUAL)
        if (rooms.isNotEmpty() || perRoom) add(CleanPlan.PER_ROOM)
    }

    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        if (plans.size > 1) {
            Box(Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp)) {
                ModeOptionSelector("Mode", plans.map { it.label }, plans.indexOf(plan), !busy) {
                    if (plans[it] != plan) onPlanSelected(plans[it])
                }
            }
        }
        error?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (smart) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("SmartPlan picks suction, water and route for each room.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CountSelector(cleaningCount, onCountChange)
            }
        } else if (perRoom) {
            if (roomModesLoaded == true) {
                RoomCleanModesEditor(rooms, roomCleanModes, busy, supportsDeepRoute, onSaveRoomModes)
            } else {
                Text(
                    if (roomModesLoaded == null) "Reading the room settings from the robot."
                    else "Couldn't read the room settings from the robot. Close this sheet and open it again.",
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                val tabs = listOf("Vac & Mop", "Mop", "Vacuum") +
                    if (supportsVacuumThenMop || currentSequenceType == 1) listOf("Vac → Mop") else emptyList()
                tabs.forEachIndexed { i, title ->
                    Tab(
                        selected = selectedTab == i,
                        enabled = !busy,
                        onClick = { onModeSelected(i) },
                        text = { Text(title) },
                    )
                }
            }

            Box(Modifier.fillMaxWidth().heightIn(min = 380.dp)) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    val subtitle = when (selectedTab) {
                        0 -> "Vac & Mop for daily clean"
                        1 -> "Mop only for delicate floors"
                        3 -> "Vacuum first, then mop"
                        else -> "Vacuum only mode"
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    val suction = @Composable {
                        ModeOptionSelector("Suction power", FAN_OPTIONS.map { it.second }, FAN_OPTIONS.indexOfFirst { it.first == currentFanPower }, !busy) { onFanPowerSelected(FAN_OPTIONS[it].first) }
                    }
                    val water = @Composable {
                        val options = if (selectedTab == 3) WATER_OPTIONS.filter { it.first != WaterBoxMode.OFF } else WATER_OPTIONS
                        ModeOptionSelector("Water flow", options.map { it.second }, options.indexOfFirst { it.first == WaterBoxMode.normalize(currentWaterMode) }, !busy) { onWaterModeSelected(options[it].first) }
                    }
                    val route = @Composable {
                        val baseOptions = if (supportsDeepRoute) ROUTE_OPTIONS else ROUTE_OPTIONS.filter { it.first != MopRoute.DEEP }
                        val options = if (selectedTab == 3 && !supportsCleanEfficiency) {
                            baseOptions.filter { it.first == MopRoute.STANDARD || it.first == MopRoute.FAST }
                        } else baseOptions
                        ModeOptionSelector("Route", options.map { it.second }, options.indexOfFirst { it.first == currentRoute }, !busy) { onRouteSelected(options[it].first) }
                    }

                    when (selectedTab) {
                        0 -> { suction(); water(); CountSelector(cleaningCount, onCountChange); route() }
                        1 -> { water(); CountSelector(cleaningCount, onCountChange); route() }
                        2 -> { suction(); CountSelector(cleaningCount, onCountChange); route() }
                        3 -> { suction(); water(); route() }
                    }
                }
            }
        }
    }
}

private enum class CleanPlan(val label: String) {
    SMART("SmartPlan"),
    MANUAL("Manual"),
    PER_ROOM("Per room"),
}

private fun roomModeSummary(mode: RoomCleanMode): String {
    val fan = ROOM_FAN_OPTIONS.firstOrNull { it.first == mode.fanPower }?.second ?: "Other"
    val water = WATER_OPTIONS.firstOrNull { it.first == WaterBoxMode.normalize(mode.waterBoxMode) }?.second ?: "Other"
    return when {
        mode.waterBoxMode == WaterBoxMode.OFF -> "Vacuum $fan"
        mode.fanPower == VacuumFanPower.OFF -> "Mop $water"
        else -> "Vacuum $fan, mop $water"
    }
}

/**
 * One row per room on the map; a tapped room opens its suction, water and route. Nothing is sent
 * until Save, which writes every room in one command.
 */
@Composable
private fun RoomCleanModesEditor(
    rooms: List<ParsedMapRoom>,
    stored: List<RoomCleanMode>,
    busy: Boolean,
    supportsDeepRoute: Boolean,
    onSave: (List<RoomCleanMode>) -> Unit,
) {
    val routeOptions = if (supportsDeepRoute) ROUTE_OPTIONS else ROUTE_OPTIONS.filter { it.first != MopRoute.DEEP }
    val saved = remember(rooms, stored) { roomCleanModesFor(rooms.map { it.id }, stored) }
    var draft by remember(saved) { mutableStateOf(saved) }
    var openSegment by remember { mutableStateOf<Int?>(null) }
    // Rooms the robot has no settings for yet still need the first save.
    val unsaved = draft != saved || rooms.any { room -> stored.none { it.segment == room.id } }

    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            if (rooms.isEmpty()) "Load the map to set up each room."
            else "Each room is cleaned with its own suction, water and route.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            rooms.forEachIndexed { index, room ->
                val mode = draft.firstOrNull { it.segment == room.id } ?: return@forEachIndexed
                val open = openSegment == room.id
                val update = { changed: RoomCleanMode ->
                    draft = draft.map { if (it.segment == room.id) changed else it }
                }
                if (index > 0) HorizontalDivider()
                Surface(onClick = { openSegment = if (open) null else room.id }, color = Color.Transparent) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            room.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(roomModeSummary(mode), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                if (open) {
                    Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        ModeOptionSelector("Suction power", ROOM_FAN_OPTIONS.map { it.second }, ROOM_FAN_OPTIONS.indexOfFirst { it.first == mode.fanPower }, !busy) {
                            val fan = ROOM_FAN_OPTIONS[it].first
                            // A room with neither suction nor water would not be cleaned at all.
                            val water = if (fan == VacuumFanPower.OFF && mode.waterBoxMode == WaterBoxMode.OFF) WaterBoxMode.LOW else mode.waterBoxMode
                            update(mode.copy(fanPower = fan, waterBoxMode = water))
                        }
                        ModeOptionSelector("Water flow", WATER_OPTIONS.map { it.second }, WATER_OPTIONS.indexOfFirst { it.first == WaterBoxMode.normalize(mode.waterBoxMode) }, !busy) {
                            val water = WATER_OPTIONS[it].first
                            val fan = if (water == WaterBoxMode.OFF && mode.fanPower == VacuumFanPower.OFF) VacuumFanPower.BALANCED else mode.fanPower
                            // The route is hidden without water. A Qrevo S Pro (02.33.88) refuses Deep and Deep+ in a
                            // room that vacuums and a Qrevo Curv 2 Flow refuses Deep in any room, so a hidden one
                            // would make the whole save fail.
                            val route = if (water == WaterBoxMode.OFF && mode.mopMode in DEEP_ROUTES) MopRoute.STANDARD else mode.mopMode
                            update(mode.copy(fanPower = fan, waterBoxMode = water, mopMode = route))
                        }
                        if (mode.waterBoxMode != WaterBoxMode.OFF) {
                            ModeOptionSelector("Route", routeOptions.map { it.second }, routeOptions.indexOfFirst { it.first == mode.mopMode }, !busy) {
                                update(mode.copy(mopMode = routeOptions[it].first))
                            }
                        }
                    }
                }
            }
        }
        if (rooms.isNotEmpty()) {
            Button(onClick = { onSave(draft) }, enabled = !busy && unsaved, modifier = Modifier.fillMaxWidth()) {
                Text("Save room settings")
            }
        }
    }
}

@Composable
private fun ModeOptionSelector(label: String, options: List<String>, selectedIndex: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    val currentValue = options.getOrElse(selectedIndex) { "" }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(currentValue, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { index, option ->
                val selected = selectedIndex == index
                Surface(
                    onClick = { if (enabled) onSelect(index) },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(option, modifier = Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun CountSelector(selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Cleaning count", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(if (selected == 1) "once" else "twice", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2).forEach { count ->
                val isSelected = selected == count
                Surface(onClick = { onSelect(count) }, modifier = Modifier.weight(1f), shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text("×$count", modifier = Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DockSheetContent(
    status: VacuumStatus,
    busy: Boolean,
    dockSettings: DockSettings,
    dockCapabilities: DockCapabilities,
    onEmptyDustbin: () -> Unit,
    onWashMop: () -> Unit,
    onDryMop: () -> Unit,
    onStopDry: () -> Unit,
    onWashModeChange: (Int) -> Unit,
    onWashFrequencyChange: (Int, Int?) -> Unit,
    onAutoEmptyModeChange: (Int) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        SecondaryTabRow(selectedTabIndex = selectedTab) {
            listOf("Dock control", "Dock settings").forEachIndexed { i, title ->
                Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(title) })
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 340.dp)) {
            when (selectedTab) {
                0 -> DockControlTab(status, busy, onEmptyDustbin, onWashMop, onDryMop, onStopDry)
                1 -> DockSettingsTab(
                    dockSettings, dockCapabilities, status.dockType, status.dockStatus, busy,
                    onWashModeChange, onWashFrequencyChange, onAutoEmptyModeChange,
                )
            }
        }
    }
}

@Composable
private fun DockControlTab(
    status: VacuumStatus,
    busy: Boolean,
    onEmptyDustbin: () -> Unit,
    onWashMop: () -> Unit,
    onDryMop: () -> Unit,
    onStopDry: () -> Unit,
) {
    val waterAttached = status.waterBoxStatus == 1
    val dockError = status.dockErrorStatus
    val drying = status.dryStatus == 1 || status.state == VacuumStateCodes.DRYING_MOP

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            DockStatusRow(
                label = "Clean water tank",
                value = when {
                    dockError == null -> "Unknown"
                    dockError == DockErrorCodes.WATER_EMPTY -> "Empty — refill"
                    else -> "OK"
                },
                color = when {
                    dockError == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    dockError == DockErrorCodes.WATER_EMPTY -> MaterialTheme.colorScheme.error
                    else -> AppColors.Good
                },
            )
            DockStatusRow(
                label = "Dirty water tank",
                value = when (dockError) {
                    null -> "Unknown"
                    DockErrorCodes.DIRTY_TANK_FULL -> "Full — empty it"
                    DockErrorCodes.DIRTY_TANK_LATCH_OPEN -> "Latch open"
                    else -> "OK"
                },
                color = when (dockError) {
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                    DockErrorCodes.DIRTY_TANK_FULL, DockErrorCodes.DIRTY_TANK_LATCH_OPEN -> MaterialTheme.colorScheme.error
                    else -> AppColors.Good
                },
            )
            DockStatusRow(
                label = "Dust bag",
                value = when (dockError) {
                    null -> "Unknown"
                    DockErrorCodes.NO_DUSTBIN -> "Missing"
                    DockErrorCodes.DUCT_BLOCKAGE -> "Duct blocked"
                    else -> "OK"
                },
                color = when (dockError) {
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                    DockErrorCodes.NO_DUSTBIN, DockErrorCodes.DUCT_BLOCKAGE -> MaterialTheme.colorScheme.error
                    else -> AppColors.Good
                },
            )
            if (drying) {
                DockStatusRow(
                    label = "Mop dryer",
                    value = status.remainingDryTimeSec
                        ?.takeIf { it > 0 }
                        ?.let { sec -> "Drying — ${((sec + 59) / 60)}m left" }
                        ?: "Drying",
                    color = AppColors.Warn,
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockActionButton(Modifier.weight(1f), Icons.Default.Delete, AppColors.Good, "Empty", !busy, onEmptyDustbin)
            DockActionButton(Modifier.weight(1f), Icons.Default.WaterDrop, AppColors.Water, "Wash", !busy && waterAttached, onWashMop)
            if (drying) {
                DockActionButton(Modifier.weight(1f), Icons.Default.Stop, AppColors.Warn, "Stop dry", !busy, onStopDry)
            } else {
                DockActionButton(Modifier.weight(1f), Icons.Default.Air, AppColors.Warn, "Dry", !busy, onDryMop)
            }
        }
    }
}

@Composable
private fun DockStatusRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DockActionButton(modifier: Modifier = Modifier, icon: ImageVector, iconTint: Color, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, enabled = enabled, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = if (enabled) iconTint.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, modifier = Modifier.size(20.dp), tint = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
                }
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
        }
    }
}


@Composable
private fun DockSettingsTab(
    dockSettings: DockSettings,
    dockCapabilities: DockCapabilities,
    dockType: Int?,
    dockStatus: Int?,
    busy: Boolean,
    onWashModeChange: (Int) -> Unit,
    onWashFrequencyChange: (Int, Int?) -> Unit,
    onAutoEmptyModeChange: (Int) -> Unit,
) {
    var dialogTarget by remember { mutableStateOf<String?>(null) }
    val washFrequencyOptions = dockCapabilities.washFrequencyOptions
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

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DockSettingCard(Modifier.weight(1f), Icons.Default.Repeat, AppColors.Water, "Mop wash frequency", washFrequencyLabel(smartWash), washFrequencyEnabled) { dialogTarget = "wash_freq" }
            DockSettingCard(Modifier.weight(1f), Icons.Default.WaterDrop, AppColors.Water, "Washing mode", dockCapabilities.washModeLabel(dockSettings.washMode, dockType), washModeEnabled) { dialogTarget = "wash_mode" }
        }
        DockSettingCard(Modifier.fillMaxWidth(), Icons.Default.Delete, MaterialTheme.colorScheme.primary, "Auto-empty mode", dockCapabilities.autoEmptyModeLabel(dockSettings.autoEmptyMode), autoEmptyEnabled) { dialogTarget = "auto_empty" }
    }

    when (dialogTarget) {
        "wash_freq" -> RadioPickerDialog(
            title = "Mop wash frequency",
            options = washFrequencyOptions.map { it.label },
            selected = washFrequencyIndex,
            onSelect = { washFrequencyOptions[it].let { option -> onWashFrequencyChange(option.mode, option.intervalMinutes) } },
            enabled = washFrequencyEnabled,
            onDismiss = { dialogTarget = null },
        )
        "wash_mode" -> RadioPickerDialog(
            title = "Washing mode",
            options = washModes.map { it.second },
            selected = washModeIndex,
            onSelect = { onWashModeChange(washModes[it].first) },
            enabled = washModeEnabled,
            onDismiss = { dialogTarget = null },
        )
        "auto_empty" -> RadioPickerDialog(
            title = "Auto-empty mode",
            options = autoEmptyModes.map { it.second },
            selected = autoEmptyModes.indexOfFirst { it.first == dockSettings.autoEmptyMode },
            onSelect = { onAutoEmptyModeChange(autoEmptyModes[it].first) },
            enabled = autoEmptyEnabled,
            onDismiss = { dialogTarget = null },
        )
    }
}

@Composable
private fun DockSettingCard(modifier: Modifier, icon: ImageVector, iconTint: Color, title: String, value: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, enabled = enabled, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = CircleShape, color = iconTint.copy(alpha = 0.15f), modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(18.dp), iconTint) }
            }
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(14.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RadioPickerDialog(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, enabled: Boolean, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, label ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        RadioButton(selected = selected == index, enabled = enabled, onClick = { onSelect(index); onDismiss() })
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }, modifier = Modifier.awayFromFold()
    )
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomsSheetContent(
    rooms: List<ParsedMapRoom>,
    selectedRoomIds: List<Int>,
    busy: Boolean,
    onRoomToggle: (Int) -> Unit,
    onCleanRooms: () -> Unit,
    onLoadMap: () -> Unit,
    onDefaultOrder: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Select rooms", style = MaterialTheme.typography.headlineSmall)
        if (rooms.isEmpty()) {
            Text("Load the map first to discover your rooms.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onLoadMap, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Load map")
            }
        } else {
            val hint = if (selectedRoomIds.isEmpty())
                "Tap rooms to select — they'll be cleaned in the order you pick."
            else
                "${selectedRoomIds.size} selected — tap to reorder or remove."
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rooms.forEach { room ->
                    val order = selectedRoomIds.indexOf(room.id).takeIf { it >= 0 }?.plus(1)
                    FilterChip(
                        selected = room.id in selectedRoomIds,
                        onClick = { onRoomToggle(room.id) },
                        enabled = !busy,
                        label = {
                            if (order != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("$order", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                                        }
                                    }
                                    Text(room.name)
                                }
                            } else {
                                Text(room.name)
                            }
                        },
                    )
                }
            }
            Button(onClick = onCleanRooms, enabled = !busy && selectedRoomIds.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.extraLarge) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text("Clean selected rooms")
            }
            TextButton(onClick = onDefaultOrder, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Default cleaning order")
            }
        }
    }
}

/**
 * The order a full clean goes through the rooms in. Starts from the saved order, with rooms it
 * does not name added at the end; arrows move a room up or down.
 */
@Composable
private fun CleanOrderSheetContent(
    rooms: List<ParsedMapRoom>,
    savedOrder: List<Int>,
    busy: Boolean,
    onSave: (List<Int>) -> Unit,
    onRemove: () -> Unit,
) {
    val initial = remember(rooms, savedOrder) {
        val onMap = rooms.map { it.id }
        (savedOrder.filter { it in onMap } + onMap).distinct()
    }
    var order by remember(initial) { mutableStateOf(initial) }
    val names = remember(rooms) { rooms.associate { it.id to it.name } }
    fun move(from: Int, to: Int) {
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Default cleaning order", style = MaterialTheme.typography.headlineSmall)
        Text(
            if (rooms.isEmpty()) "Load the map first to discover your rooms."
            else "Clean without picking rooms goes through them in this order. Rooms you pick are still cleaned in the order you tap them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            order.forEachIndexed { index, roomId ->
                if (index > 0) HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Text(
                        names[roomId] ?: "Room $roomId",
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { move(index, index - 1) }, enabled = !busy && index > 0) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${names[roomId] ?: "room"} up")
                    }
                    IconButton(onClick = { move(index, index + 1) }, enabled = !busy && index < order.lastIndex) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${names[roomId] ?: "room"} down")
                    }
                }
            }
        }
        if (rooms.isNotEmpty()) {
            Button(
                onClick = { onSave(order) },
                enabled = !busy && order != savedOrder,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Text("Save order")
            }
        }
        if (savedOrder.isNotEmpty()) {
            TextButton(onClick = onRemove, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Remove default order")
            }
        }
    }
}


@Composable
private fun MapsSheetContent(
    floorMaps: List<FloorMap>,
    currentFloorFlag: Int,
    loading: Boolean,
    busy: Boolean,
    blockedReason: String?,
    canAddMap: Boolean,
    unsavedMap: Boolean,
    mapSaving: Boolean?,
    multiLevel: Boolean?,
    smartSwitching: Boolean?,
    onMultiLevelChange: (Boolean) -> Unit,
    onSmartSwitchingChange: (Boolean) -> Unit,
    onEnableMapSaving: () -> Unit,
    onLoad: (Int) -> Unit,
    onRename: (FloorMap) -> Unit,
    onDelete: (FloorMap) -> Unit,
    onBackup: (FloorMap, picture: ParsedMap?) -> Unit,
    onRestore: (FloorMap, backupPicture: ParsedMap?) -> Unit,
    loadSavedMap: suspend (mapFlag: Int, backup: Boolean) -> ParsedMap,
    onStartMapping: () -> Unit,
    onSaveNewMap: () -> Unit,
    onRecheck: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Maps", style = MaterialTheme.typography.headlineSmall)
        Text(
            "The maps stored on your robot. The robot keeps one backup of each map: back it up while " +
                "the map looks right, and restore it if the map goes wrong. Moved the dock somewhere the " +
                "map doesn't cover? Delete the map, then let the robot map the home again.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (blockedReason != null) {
            Text(blockedReason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        val canManage = !busy && !loading && blockedReason == null

        // A picture of each saved map and its backup, fetched when the sheet opens and again for a
        // map or backup the robot reports as changed.
        val previews = remember { mutableStateMapOf<String, ParsedMap>() }
        val failedPreviews = remember { mutableStateMapOf<String, Boolean>() }
        LaunchedEffect(floorMaps) {
            for (floor in floorMaps) {
                for (backup in listOf(false, true)) {
                    if (backup && floor.backupAt == null) continue
                    val key = previewKey(floor, backup)
                    if (key in previews) continue
                    failedPreviews.remove(key)
                    try {
                        previews[key] = loadSavedMap(floor.mapFlag, backup)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failedPreviews[key] = true
                    }
                }
            }
        }

        // A robot that holds saved maps keeps maps, whatever its status says.
        if (mapSaving == false && floorMaps.isEmpty() && !loading) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Map saving is off", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "This robot does not keep a map yet, so there are no rooms, zones or floors to work with. " +
                            "Turn map saving on to let it store one.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = onEnableMapSaving, enabled = canManage, modifier = Modifier.fillMaxWidth()) {
                        Text("Turn on map saving")
                    }
                }
            }
        }

        if (multiLevel != null) {
            SettingSwitchRow(
                title = "Multi-level maps",
                subtitle = "Keep up to one map per floor. Turning this off keeps one map and deletes the rest.",
                checked = multiLevel,
                enabled = canManage,
                onCheckedChange = onMultiLevelChange,
            )
            if (multiLevel && smartSwitching != null) {
                SettingSwitchRow(
                    title = "Recognise the floor automatically",
                    subtitle = "Off: you pick the map before cleaning another floor.",
                    checked = smartSwitching,
                    enabled = canManage,
                    onCheckedChange = onSmartSwitchingChange,
                )
            }
            HorizontalDivider()
        }

        if (unsavedMap) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("New map not saved", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "The robot has built a new map. Stop the mapping run when it has covered the home, " +
                            "then save it so it is kept and split into rooms.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = onSaveNewMap, enabled = canManage, modifier = Modifier.fillMaxWidth()) {
                        Text("Save new map")
                    }
                }
            }
        }

        when {
            loading && floorMaps.isEmpty() -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Checking robot for saved maps…", style = MaterialTheme.typography.bodyMedium)
                }
            }

            floorMaps.isEmpty() -> {
                Text("No saved maps on the robot.", style = MaterialTheme.typography.titleSmall)
                Text(
                    "The robot leaves the dock and drives through the home to build a new map. Stop it once " +
                        "it has covered everything, then save the map here. Open the doors to every room you want on it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onStartMapping, enabled = canManage && !unsavedMap, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Map, null); Spacer(Modifier.width(8.dp)); Text("Map the home")
                }
                OutlinedButton(onClick = onRecheck, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Re-check")
                }
            }

            else -> {
                floorMaps.forEach { floor ->
                    val selected = floor.mapFlag == currentFloorFlag
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(floor.name, style = MaterialTheme.typography.bodyLarge)
                            if (selected) {
                                Text("Currently loaded", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                floor.backupAt?.let { "Backup from ${formatCleanRecordTime(it)}" } ?: "No backup yet",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onRename(floor) }, enabled = canManage) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename ${floor.name}")
                        }
                        IconButton(onClick = { onDelete(floor) }, enabled = canManage) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete ${floor.name}",
                                tint = if (canManage) MaterialTheme.colorScheme.error else LocalContentColor.current,
                            )
                        }
                        // Loading only matters when there is another map to switch to.
                        if (floorMaps.size > 1) {
                            Button(onClick = { onLoad(floor.mapFlag) }, enabled = !busy && !selected) {
                                Text(if (selected) "Loaded" else "Load")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SavedMapPreview(
                            label = "Map",
                            map = previews[previewKey(floor, backup = false)],
                            failed = failedPreviews[previewKey(floor, backup = false)] == true,
                            modifier = Modifier.weight(1f),
                        )
                        if (floor.backupAt != null) {
                            SavedMapPreview(
                                label = "Backup",
                                map = previews[previewKey(floor, backup = true)],
                                failed = failedPreviews[previewKey(floor, backup = true)] == true,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                        OutlinedButton(onClick = { onBackup(floor, previews[previewKey(floor, backup = false)]) }, enabled = canManage) {
                            Text("Back up now")
                        }
                        // Restoring was only captured for the loaded map.
                        OutlinedButton(onClick = { onRestore(floor, previews[previewKey(floor, backup = true)]) }, enabled = canManage && selected && floor.backupAt != null) {
                            Text("Restore backup")
                        }
                    }
                    HorizontalDivider()
                }
                if (canAddMap) {
                    OutlinedButton(onClick = onStartMapping, enabled = canManage && !unsavedMap, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Map, null); Spacer(Modifier.width(8.dp)); Text("Map another floor")
                    }
                }
                TextButton(onClick = onRecheck, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Re-check")
                }
            }
        }
    }
}

@Composable
private fun RenameMapDialog(floor: FloorMap, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(floor) { mutableStateOf(floor.name) }
    val problem = mapNameBlocker(name.trim())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename map") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Map name") },
                isError = problem != null && name.isNotEmpty(),
                supportingText = { if (problem != null && name.isNotEmpty()) Text(problem) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = problem == null && name.trim() != floor.name) {
                Text("Rename")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }, modifier = Modifier.awayFromFold()
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

/** Turning multi-level maps off keeps one map; the robot deletes the others (captured). */
@Composable
private fun KeepMapDialog(
    floorMaps: List<FloorMap>,
    currentFloorFlag: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var keep by remember(floorMaps) {
        mutableStateOf(floorMaps.find { it.mapFlag == currentFloorFlag }?.mapFlag ?: floorMaps.first().mapFlag)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keep which map?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Single-level mode keeps one map. The robot deletes the others with their rooms " +
                        "and zones. This can't be undone.",
                )
                floorMaps.forEach { floor ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = keep == floor.mapFlag, onClick = { keep = floor.mapFlag })
                        Text(floor.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(keep) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Keep this map") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }, modifier = Modifier.awayFromFold()
    )
}

/** Changes when the robot stores the map or its backup again, so a new picture is fetched. */
private fun previewKey(floor: FloorMap, backup: Boolean): String =
    if (backup) "${floor.mapFlag}:backup:${floor.backupAt}" else "${floor.mapFlag}:map:${floor.savedAt}"

/** A small picture of a saved map or its backup in the map list. */
@Composable
private fun SavedMapPreview(label: String, map: ParsedMap?, failed: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            when {
                map != null -> SavedMapImage(map, Modifier.fillMaxSize().padding(6.dp))
                failed -> Text("Couldn't load", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
    }
}

/**
 * The [MapView] matching [SavedMapImage]'s cropped and centred floor plan, so obstacle badges and tap
 * hit-testing go through the exact same [drawObstacles] and [obstacleAt] path as the live map.
 */
internal fun savedMapView(
    bounds: MapContentBounds,
    bitmapWidth: Int,
    bitmapHeight: Int,
    canvasW: Float,
    canvasH: Float,
    rotationDegrees: Int,
): MapView {
    val usable = bounds.isUsable
    val srcLeft = (if (usable) bounds.left * bitmapWidth else 0f).toInt()
    val srcTop = (if (usable) bounds.top * bitmapHeight else 0f).toInt()
    val srcW = (if (usable) bounds.width * bitmapWidth else bitmapWidth.toFloat()).toInt().coerceAtLeast(1)
    val srcH = (if (usable) bounds.height * bitmapHeight else bitmapHeight.toFloat()).toInt().coerceAtLeast(1)
    val sideways = rotationDegrees % 180 != 0
    val scale = minOf(
        canvasW / (if (sideways) srcH else srcW).toFloat(),
        canvasH / (if (sideways) srcW else srcH).toFloat(),
    )
    return MapView(
        canvasW = canvasW,
        canvasH = canvasH,
        centerX = srcLeft + srcW / 2f,
        centerY = srcTop + srcH / 2f,
        k = scale,
        pan = Offset.Zero,
        yawDegrees = rotationDegrees.toFloat(),
        squash = 1f,
    )
}

/** The floor plan of [map], cut to the part that holds floor and fitted into the space. */
@Composable
internal fun SavedMapImage(
    map: ParsedMap,
    modifier: Modifier = Modifier,
    rotationDegrees: Int = 0,
    showObstacles: Boolean = false,
    onObstacleTap: ((MapObstacle) -> Unit)? = null,
) {
    val bitmap = rememberMapBitmap(map)
    val bounds = remember(map) { map.contentBoundsNorm() }
    val obstacleIcons = if (showObstacles) rememberObstacleIcons() else emptyMap()
    val cellScale = bitmap.width / map.width.coerceAtLeast(1).toFloat()
    val currentOnObstacleTap by rememberUpdatedState(onObstacleTap)
    val hasObstacles = remember(map, showObstacles) {
        showObstacles && map.obstacles.any { !map.isErasedMm(it.x, it.y) }
    }
    val tapMod = if (hasObstacles && onObstacleTap != null) {
        modifier.pointerInput(map, bounds, bitmap.width, bitmap.height, rotationDegrees) {
            detectTapGestures { tap ->
                val view = savedMapView(
                    bounds, bitmap.width, bitmap.height,
                    size.width.toFloat(), size.height.toFloat(), rotationDegrees,
                )
                map.obstacleAt(tap, view, cellScale, 20.dp.toPx())
                    ?.let { currentOnObstacleTap?.invoke(it) }
            }
        }
    } else {
        modifier
    }
    Canvas(tapMod) {
        val usable = bounds.isUsable
        val srcLeft = (if (usable) bounds.left * bitmap.width else 0f).toInt()
        val srcTop = (if (usable) bounds.top * bitmap.height else 0f).toInt()
        val srcW = (if (usable) bounds.width * bitmap.width else bitmap.width.toFloat()).toInt().coerceAtLeast(1)
        val srcH = (if (usable) bounds.height * bitmap.height else bitmap.height.toFloat()).toInt().coerceAtLeast(1)
        val sideways = rotationDegrees % 180 != 0
        val scale = minOf(
            size.width / (if (sideways) srcH else srcW).toFloat(),
            size.height / (if (sideways) srcW else srcH).toFloat(),
        )
        val dstW = srcW * scale
        val dstH = srcH * scale
        rotate(rotationDegrees.toFloat()) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset(srcLeft, srcTop),
                srcSize = IntSize(srcW, srcH),
                dstOffset = IntOffset(((size.width - dstW) / 2).toInt(), ((size.height - dstH) / 2).toInt()),
                dstSize = IntSize(dstW.toInt(), dstH.toInt()),
                filterQuality = FilterQuality.Low,
            )
        }
        if (hasObstacles) {
            val view = savedMapView(bounds, bitmap.width, bitmap.height, size.width, size.height, rotationDegrees)
            drawObstacles(map, view, cellScale, obstacleIcons)
        }
    }
}

@Composable
private fun BackupMapDialog(floor: FloorMap, picture: ParsedMap?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Back up \"${floor.name}\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // The map as the robot will save it; absent while the sheet is still fetching it.
                picture?.let { DialogMapPicture(it) }
                Text(
                    "The robot saves this map as it is now, with its rooms, zones, walls and carpets. " +
                        (floor.backupAt?.let { "It keeps one backup per map, so this replaces the backup from ${formatCleanRecordTime(it)}." }
                            ?: "It keeps one backup per map."),
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Back up") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }, modifier = Modifier.awayFromFold()
    )
}

@Composable
private fun RestoreBackupDialog(floor: FloorMap, picture: ParsedMap?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore \"${floor.name}\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // The backup the map goes back to; absent while the sheet is still fetching it.
                picture?.let { DialogMapPicture(it) }
                Text(
                    "The map goes back to the backup from ${floor.backupAt?.let { formatCleanRecordTime(it) } ?: "earlier"}. " +
                        "Everything changed on it since then is lost: rooms, room names, no-go zones, walls, carpets " +
                        "and thresholds. Check your routines afterwards.",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Restore") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }, modifier = Modifier.awayFromFold()
    )
}

/** A saved map's picture at the top of a backup or restore dialog. */
@Composable
private fun DialogMapPicture(map: ParsedMap) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        SavedMapImage(map, Modifier.fillMaxSize().padding(8.dp))
    }
}

@Composable
private fun DeleteMapDialog(floor: FloorMap, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Delete \"${floor.name}\"?") },
        text = {
            Text(
                "The robot forgets this map and everything on it: rooms, room names, floor types, " +
                    "no-go zones, walls, carpets and thresholds. This can't be undone.",
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Delete map") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }, modifier = Modifier.awayFromFold()
    )
}


@Composable
private fun batteryColor(battery: Int?): Color = when {
    battery == null -> MaterialTheme.colorScheme.onSurfaceVariant
    battery <= 15 -> MaterialTheme.colorScheme.error
    battery <= 40 -> AppColors.Warn
    else -> AppColors.Good
}

@Composable
private fun stateLabel(state: Int?): String =
    if (state == null) "—" else VacuumStateCodes.describe(state)

private fun dryingLabel(remainingDrySec: Long?): String {
    val left = remainingDrySec?.takeIf { it > 0 }?.let { s ->
        val m = s / 60
        if (m >= 60) "${m / 60}h ${m % 60}m left" else "${m}m left"
    }
    return if (left != null) "Drying mop · $left" else "Drying mop"
}


private fun isBusyState(state: Int?): Boolean = when (state) {
    null,
    VacuumStateCodes.IDLE,
    VacuumStateCodes.NOT_CHARGING,
    VacuumStateCodes.CHARGING,
    VacuumStateCodes.CHARGER_DISCONNECTED,
    VacuumStateCodes.CHARGING_COMPLETE,
    VacuumStateCodes.OFFLINE,
    VacuumStateCodes.SHUTTING_DOWN -> false
    else -> true
}

@Composable
private fun PulsingDot(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "alpha",
    )
    Box(
        modifier = modifier
            .size(8.dp)
            .background(color.copy(alpha = alpha), CircleShape),
    )
}

@Composable
private fun stateTint(state: Int?): Color = when (state) {
    VacuumStateCodes.WASHING_MOP, VacuumStateCodes.GOING_TO_WASH_MOP,
    VacuumStateCodes.DRYING_MOP, VacuumStateCodes.WASHING_MOP_ALT -> MaterialTheme.colorScheme.tertiary
    VacuumStateCodes.ERROR, VacuumStateCodes.CHARGING_ERROR -> MaterialTheme.colorScheme.error
    VacuumStateCodes.CLEANING, VacuumStateCodes.SEGMENT_CLEANING,
    VacuumStateCodes.ZONED_CLEANING, VacuumStateCodes.SPOT_CLEANING,
    VacuumStateCodes.STARTING, VacuumStateCodes.MANUAL_MODE,
    VacuumStateCodes.REMOTE_CONTROL_ACTIVE, VacuumStateCodes.PAUSED,
    VacuumStateCodes.RETURNING_HOME, VacuumStateCodes.DOCKING,
    VacuumStateCodes.GOING_TO_TARGET, VacuumStateCodes.MAPPING -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
