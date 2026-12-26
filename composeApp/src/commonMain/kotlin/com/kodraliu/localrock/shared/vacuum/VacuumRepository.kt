package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.device.DeviceApiException
import com.kodraliu.localrock.shared.schedule.ScheduleEnablement
import com.kodraliu.localrock.shared.schedule.ScheduleException
import com.kodraliu.localrock.shared.schedule.ServerJobCreation
import com.kodraliu.localrock.shared.schedule.ServerJobDeletion
import com.kodraliu.localrock.shared.schedule.nativeTimerState
import com.kodraliu.localrock.shared.schedule.NativeTimerRestoration
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.kodraliu.localrock.shared.model.Room
import com.kodraliu.localrock.shared.mqtt.MqttClient
import com.kodraliu.localrock.shared.mqtt.MqttClientException
import com.kodraliu.localrock.shared.mqtt.MqttTopics
import com.kodraliu.localrock.shared.protocol.V1Response
import com.kodraliu.localrock.shared.protocol.saveDebugBlob
import com.kodraliu.localrock.shared.vacuum.map.DOOR_SILL_TYPE_REAL
import com.kodraliu.localrock.shared.vacuum.map.FloorMaterial
import com.kodraliu.localrock.shared.vacuum.map.INHERIT_GLOBAL_CARPET_FLAGS
import com.kodraliu.localrock.shared.vacuum.map.MapFormat
import com.kodraliu.localrock.shared.vacuum.map.MapZone
import com.kodraliu.localrock.shared.vacuum.map.NEW_RECT_CARPET_FLAGS
import com.kodraliu.localrock.shared.vacuum.map.ParsedMap
import com.kodraliu.localrock.shared.vacuum.map.ParsedMapRoom
import com.kodraliu.localrock.shared.vacuum.map.VirtualWall
import com.kodraliu.localrock.shared.vacuum.map.ZoneKind
import com.kodraliu.localrock.shared.vacuum.map.parseB01Map
import com.kodraliu.localrock.shared.vacuum.map.parseLegacyMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull


class VacuumRepository(
    duid: String,
    localKey: String,
    private val rriotKeyProvider: () -> String,
    private val mqttClient: MqttClient,
    topicsProvider: () -> MqttTopics,
    private val nowEpochSeconds: () -> Int,
    private val pollIntervalMs: Long = 5_000L,
    private val demo: Boolean = false,
    private val scheduleMirror: ScheduleMirror? = null,
) {
    val session: VacuumSession = VacuumSession(
        localKey = localKey,
        mqtt = mqttClient,
        topicsProvider = topicsProvider,
        nowEpochSeconds = nowEpochSeconds,
        demo = demo,
    )
    val duid: String = duid

    private val _status = MutableStateFlow(VacuumStatus())
    val status: StateFlow<VacuumStatus> = _status

    private val _mapBytes = MutableStateFlow<ByteArray?>(null)
    val mapBytes: StateFlow<ByteArray?> = _mapBytes

    private val _parsedMap = MutableStateFlow<ParsedMap?>(null)
    val parsedMap: StateFlow<ParsedMap?> = _parsedMap

    private val _mapStatus = MutableStateFlow("idle")
    val mapStatus: StateFlow<String> = _mapStatus

    private val _rooms = MutableStateFlow<List<ParsedMapRoom>>(emptyList())
    val rooms: StateFlow<List<ParsedMapRoom>> = _rooms


    private var homeRoomNames: Map<Long, String> = emptyMap()   // roomId -> name
    private var segmentToRoomId: Map<Int, Long> = emptyMap()     // map segment id -> roomId

    /**
     * The robot's segment table exactly as `get_room_mapping` returned it: segment, room id (kept
     * as the raw string) and tag. `name_segment` must be sent the whole table, so entries this app
     * does not change are written back unchanged. Null until read, or when the answer could not
     * be parsed; empty when the robot has no rooms assigned yet.
     */
    private var rawSegmentTable: List<SegmentEntry>? = null

    private val _consumableStatus = MutableStateFlow<ConsumableStatus?>(null)
    val consumableStatus: StateFlow<ConsumableStatus?> = _consumableStatus

    private val _consumableError = MutableStateFlow<String?>(null)
    val consumableError: StateFlow<String?> = _consumableError

    private val _cleanHistory = MutableStateFlow<List<CleanRecord>>(emptyList())
    val cleanHistory: StateFlow<List<CleanRecord>> = _cleanHistory

    private val _timers = MutableStateFlow<List<CleanTimer>>(emptyList())
    val timers: StateFlow<List<CleanTimer>> = _timers

    private val _robotSettings = MutableStateFlow(RobotSettings())
    val robotSettings: StateFlow<RobotSettings> = _robotSettings

    private val _robotFeatureSet = MutableStateFlow<String?>(null)

    /** The feature flags the robot reports itself; null until it has answered. */
    val robotFeatureSet: StateFlow<String?> = _robotFeatureSet

    private val _robotNewFeatureInfo = MutableStateFlow<Long?>(null)
    val robotNewFeatureInfo: StateFlow<Long?> = _robotNewFeatureInfo
    private val _furnitureSupport = MutableStateFlow(FurnitureSupport.UNKNOWN)
    val furnitureSupport: StateFlow<FurnitureSupport> = _furnitureSupport
    private val featureReadMutex = Mutex()

    suspend fun fetchRobotFeatureSet() {
        if (_robotFeatureSet.value != null && _robotNewFeatureInfo.value != null) return
        fetchFurnitureSupport()
    }

    /** Refresh the shared feature snapshot; failed reads cannot authorize furniture writes. */
    suspend fun fetchFurnitureSupport(): FurnitureSupport = featureReadMutex.withLock {
        // Furniture writes require a fresh read; unrelated settings keep the last shared snapshot.
        _furnitureSupport.value = FurnitureSupport.UNKNOWN
        if (demo) return@withLock FurnitureSupport.UNKNOWN
        val result = session.getInitStatus().requireOk("app_get_init_status").result
        _robotFeatureSet.value = featureSetFromInitStatus(result)
        _robotNewFeatureInfo.value = newFeatureInfoFromInitStatus(result)
        furnitureSupportFromFlags(_robotNewFeatureInfo.value).also { _furnitureSupport.value = it }
    }

    private val _dockSettings = MutableStateFlow(DockSettings())
    val dockSettings: StateFlow<DockSettings> = _dockSettings

    private val _cleanSummary = MutableStateFlow<CleanSummary?>(null)
    val cleanSummary: StateFlow<CleanSummary?> = _cleanSummary

    private val _dndSettings = MutableStateFlow<DndSettings?>(null)
    val dndSettings: StateFlow<DndSettings?> = _dndSettings

    private val _floorMaps = MutableStateFlow<List<FloorMap>>(emptyList())
    val floorMaps: StateFlow<List<FloorMap>> = _floorMaps

    /**
     * True once [floorMaps] holds a real answer from the robot. An empty list alone can't tell
     * "not loaded yet" from "no saved map", and map edits depend on the difference.
     */
    private val _floorMapsLoaded = MutableStateFlow(false)
    val floorMapsLoaded: StateFlow<Boolean> = _floorMapsLoaded

    /** Largest number of saved maps the robot allows (max_multi_map), once the list is read. */
    private val _maxFloorMaps = MutableStateFlow<Int?>(null)
    val maxFloorMaps: StateFlow<Int?> = _maxFloorMaps

    /** Last map this app loaded; only used until the robot's status names the loaded map. */
    private val _currentFloorFlag = MutableStateFlow(0)

    private val _mopMode = MutableStateFlow<Int?>(null)
    val mopMode: StateFlow<Int?> = _mopMode

    private val _roomCleanModes = MutableStateFlow<List<RoomCleanMode>>(emptyList())
    val roomCleanModes: StateFlow<List<RoomCleanMode>> = _roomCleanModes

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The loaded map's mapFlag, from the robot's map_status when it reports one. */
    val currentFloorFlag: StateFlow<Int> = combine(_status, _currentFloorFlag) { status, loadedHere ->
        status.loadedMapFlag?.takeIf { it != UNSAVED_MAP_FLAG } ?: loadedHere
    }.stateIn(scope, SharingStarted.Eagerly, 0)

    /** True while the robot holds a newly built map that has not been saved yet. */
    val unsavedMapPresent: StateFlow<Boolean> = _status.map { it.unsavedMapPresent }
        .stateIn(scope, SharingStarted.Eagerly, false)
    private val unansweredPolls = UnansweredPolls(STALE_LINK_FAILURE_THRESHOLD)

    /** True once several status polls in a row got no answer; false again as soon as the robot replies or pushes. */
    val unresponsive: StateFlow<Boolean> = unansweredPolls.unresponsive

    private var pollJob: Job? = null

    private val _petSearchActive = MutableStateFlow(false)
    private val petSearch = PetSearchTracker()
    private val petClock = kotlin.time.TimeSource.Monotonic.markNow()
    private var petSearchTimeoutJob: Job? = null

    /** True while a patrol that this app started as a pet search is running, so it can say "Searching for pets". */
    val petSearchActive: StateFlow<Boolean> = _petSearchActive

    init {
        // The flag lives from the start of the pet search until the patrol ends, the robot docks or it times out.
        scope.launch {
            _status.collect {
                if (petSearch.active) _petSearchActive.value = petSearch.onState(it.state, petClock.elapsedNow().inWholeMilliseconds)
            }
        }
    }
    private var dpsJob: Job? = null
    private var mapPollJob: Job? = null
    private var reconnectJob: Job? = null
    @kotlin.concurrent.Volatile
    private var activeMapPollFetch: Job? = null
    private val statusPollWake = Channel<Unit>(Channel.CONFLATED)
    private val mapPollWake = Channel<Unit>(Channel.CONFLATED)
    private var floorSwitchRefreshJob: Job? = null
    private val _floorSwitchLoading = MutableStateFlow(false)
    /** True after a map switch while the robot may still be sending the previous map (#54). */
    val floorSwitchLoading: StateFlow<Boolean> = _floorSwitchLoading
    private var floorSwitchGeneration = 0

    suspend fun attach() {
        check(pollJob == null) { "Already attached" }
        if (demo) {
            seedDemo()
            return
        }
        println("[VacLocal] attach duid=$duid")
        session.start()
        dpsJob = scope.launch {
            session.dpsUpdates.collect { dps ->
                println("[VacLocal] dps push: ${dps.keys}")
                unansweredPolls.heardFromRobot()
                _status.update { it.applyDpsPush(dps) }
            }
        }
        var sawConnected = mqttClient.connected.value
        var needsRefresh = false
        reconnectJob = scope.launch {
            mqttClient.connected.collect { up ->
                if (up) {
                    if (needsRefresh) {
                        needsRefresh = false
                        requestImmediateRefresh()
                    }
                    sawConnected = true
                } else if (sawConnected) {
                    needsRefresh = true
                }
            }
        }
        pollJob = scope.launch {

            var consecutiveFailures = 0
            while (isActive) {
                // While the link is (re)connecting a request fails at once. Wait for it instead,
                // so the first status goes out the moment it is up.
                mqttClient.connected.first { it }
                statusPollWake.tryReceive()
                runCatching { session.ensureSubscribed() }
                runCatching { session.getStatus() }
                    .onSuccess { fresh ->
                        consecutiveFailures = 0
                        unansweredPolls.heardFromRobot()
                        if (fresh != null) {
                            println("[VacLocal] get_status ok: state=${fresh.state} battery=${fresh.battery}")
                            _status.update { it.merge(fresh) }
                        } else {
                            println("[VacLocal] get_status returned null (empty result)")
                        }
                    }
                    .onFailure { e ->
                        consecutiveFailures++
                        unansweredPolls.pollFailed()
                        println("[VacLocal] get_status FAILED (#$consecutiveFailures): ${e::class.simpleName}: ${e.message}")
                        if (consecutiveFailures >= STALE_LINK_FAILURE_THRESHOLD) {
                            // A timed-out RPC is not proof of a dead socket: a slow response or a
                            // big map transfer causes the same symptom, and reconnecting then
                            // drops every in-flight request and makes it worse. Only tear down
                            // when the link is reported down or has gone completely silent.
                            val silentMs = mqttClient.millisSinceLastMessage()
                            val linkDead = !mqttClient.connected.value || silentMs >= STALE_LINK_SILENCE_MS
                            if (linkDead) {
                                println("[VacLocal] $consecutiveFailures poll failures, link silent ${silentMs}ms — forcing MQTT reconnect")
                                runCatching { mqttClient.forceReconnect() }
                            } else {
                                println("[VacLocal] $consecutiveFailures poll failures but link is alive (${silentMs}ms since last message) — not reconnecting")
                            }
                            consecutiveFailures = 0
                        }
                    }
                withTimeoutOrNull(pollIntervalMs) { statusPollWake.receive() }
            }
        }
        mapPollJob = scope.launch {
            var loaded = false
            while (isActive) {
                mqttClient.connected.first { it }
                mapPollWake.tryReceive()
                var ok = false
                var interrupted = false
                val fetch = launch(start = CoroutineStart.LAZY) {
                    try {
                        fetchMap()
                        loaded = true
                        ok = true
                    } catch (e: TimeoutCancellationException) {
                        println("[VacLocal] fetchMap FAILED: ${e::class.simpleName}: ${e.message}")
                    } catch (e: CancellationException) {
                        interrupted = true
                        throw e
                    } catch (e: Throwable) {
                        println("[VacLocal] fetchMap FAILED: ${e::class.simpleName}: ${e.message}")
                    }
                }
                activeMapPollFetch = fetch
                try {
                    fetch.start()
                    fetch.join()
                } finally {
                    if (activeMapPollFetch === fetch) activeMapPollFetch = null
                }
                waitForNextMapPoll(loaded = loaded, lastFailed = !ok && !interrupted)
            }
        }
    }

    /**
     * Cut the current status and map poll waits short so returning to the foreground or recovering
     * from an MQTT drop updates the screen at once instead of sitting out the idle 60s window.
     */
    fun requestImmediateRefresh() {
        if (demo) return
        statusPollWake.trySend(Unit)
        mapPollWake.trySend(Unit)
    }


    @kotlin.concurrent.Volatile
    private var liveMapViewers = 0

    /**
     * A screen that shows the map calls this with true while it is open and false when it closes, so the
     * robot's icon keeps up while the robot is moving. Only the camera live view uses it; the detail screen
     * keeps the normal rate. Overlapping callers are counted.
     */
    fun setLiveMapRate(on: Boolean) {
        liveMapViewers = (liveMapViewers + if (on) 1 else -1).coerceAtLeast(0)
    }

    private suspend fun waitForNextMapPoll(loaded: Boolean, lastFailed: Boolean) {
        val startedActive = _status.value.state in ACTIVE_STATES
        var waited = 0L
        while (true) {
            if (mapPollWake.tryReceive().isSuccess) break
            val active = _status.value.state in ACTIVE_STATES
            // A robot that started cleaning while this loop was sleeping out the idle minute
            // should get a live map right away.
            if (!startedActive && active) break
            val normalMs = mapPollNormalIntervalMs(loaded = loaded, lastFailed = lastFailed, active = active)
            val live = liveMapViewers > 0 && active
            if (waited >= mapPollIntervalMs(live, normalMs)) break
            if (withTimeoutOrNull(250) { mapPollWake.receive() } != null) break
            waited += 250
        }
    }

    suspend fun forceReconnect() {
        runCatching { mqttClient.forceReconnect() }
    }

    /**
     * Tear down a wedged connection (or cut reconnect backoff short) and wait for the new link.
     * Waits briefly for the supervisor to notice the teardown so callers don't observe the old
     * `connected == true` state before the fresh socket is up.
     */
    suspend fun reconnectAndAwait(timeoutMs: Long = 10_000L): Boolean {
        if (demo) return true
        if (mqttClient.connected.value) {
            runCatching { mqttClient.forceReconnect() }
            withTimeoutOrNull(RECONNECT_DROP_WAIT_MS) { mqttClient.connected.first { !it } }
        } else {
            mqttClient.retryNow()
        }
        return withTimeoutOrNull(timeoutMs) { mqttClient.connected.first { it } } != null
    }


    suspend fun refreshStatus() {
        runCatching { session.getStatus() }.getOrNull()
            ?.let { fresh ->
                unansweredPolls.heardFromRobot()
                _status.update { it.merge(fresh) }
            }
    }

    fun detach() {
        reconnectJob?.cancel(); reconnectJob = null
        pollJob?.cancel(); pollJob = null
        dpsJob?.cancel(); dpsJob = null
        activeMapPollFetch?.cancel(); activeMapPollFetch = null
        mapPollJob?.cancel(); mapPollJob = null
        floorSwitchRefreshJob?.cancel(); floorSwitchRefreshJob = null
        floorSwitchGeneration++
        _floorSwitchLoading.value = false
        scope.launch { session.close() }
    }

    suspend fun pause(): V1Response = session.appPause().requireOk("app_pause")
    suspend fun stopCleaning(): V1Response = session.appStop().requireOk("app_stop")
    suspend fun dock(): V1Response = session.appCharge().requireOk("app_charge")

    suspend fun resumeCleaning(): V1Response {
        val fresh = session.getStatus() ?: throw IllegalStateException("The robot's current task is unavailable")
        _status.update { it.merge(fresh) }
        return when (fresh.inCleaning) {
            1 -> session.appStart().requireOk("app_start")
            2 -> session.sendCommand("resume_zoned_clean").requireOk("resume_zoned_clean")
            3 -> session.sendCommand("resume_segment_clean").requireOk("resume_segment_clean")
            else -> throw IllegalStateException("There is no supported cleaning task to resume")
        }
    }


    suspend fun rooms(): V1Response {
        val resp = session.appRooms()
        val result = resp.result
        rawSegmentTable = parseSegmentTable(result)
        if (result is JsonArray) {
            // Names resolve from the first two columns, which every firmware returns.
            val mapping = parseRoomMapping(result)
            if (mapping.isNotEmpty()) {
                segmentToRoomId = mapping
                println("[VacLocal] room mapping seg->roomId=$mapping resolved=${mapping.mapValues { homeRoomNames[it.value] ?: "(no home name)" }}")
                applyRoomNames()
            }
        }
        return resp
    }


    fun setHomeRooms(rooms: List<Room>) {
        homeRoomNames = rooms.associate { it.id to it.name }
        println("[VacLocal] home rooms (roomId->name)=$homeRoomNames")
        applyRoomNames()
    }

    private fun applyRoomNames() {
        fun ParsedMapRoom.resolved() = withRoomTable(segmentToRoomId, homeRoomNames, rawSegmentTable)
        _parsedMap.update { pm -> pm?.copy(rooms = pm.rooms.map { it.resolved() }) }
        _rooms.update { list -> list.map { it.resolved() } }
    }

    /**
     * Clean [roomIds] in the order given. The robot follows its stored sequence, so that is
     * written first when it would clean them in another order. A robot that can't take the
     * sequence still cleans the rooms, in its own order.
     */
    suspend fun cleanRooms(roomIds: List<Int>, repeat: Int = 1): V1Response {
        if (roomIds.distinct().size >= 2) writeCleanSequence { stored -> cleanSequenceFor(roomIds, stored) }
        return session.appSegmentClean(roomIds, repeat).requireOk("app_segment_clean")
    }

    /**
     * Start a full clean. With a [defaultOrder] the robot's sequence is put back to it first,
     * since cleaning picked rooms may have rewritten it ([cleanRooms]). Rooms that are no longer on
     * the map are left out.
     */
    suspend fun clean(defaultOrder: List<Int> = emptyList()): V1Response {
        val onMap = _rooms.value.map { it.id }
        val order = if (onMap.isEmpty()) defaultOrder else defaultOrder.filter { it in onMap }
        if (order.isNotEmpty()) writeCleanSequence { stored -> order.takeIf { it != stored } }
        return session.appStart().requireOk("app_start")
    }

    /** Set once the robot fails a sequence command, so later cleans don't wait on it again. */
    private var cleanSequenceRefused = false

    /** Best effort: store what [wanted] returns for the robot's current sequence, if anything. */
    private suspend fun writeCleanSequence(wanted: (stored: List<Int>) -> List<Int>?) {
        if (demo || cleanSequenceRefused) return
        runCatching {
            val stored = parseCleanSequence(session.getCleanSequence().result)
            wanted(stored)?.let { session.setCleanSequence(it) }
        }.onFailure {
            if (it is CancellationException) throw it
            println("[VacLocal] room order not stored: $it")
            cleanSequenceRefused = true
        }
    }

    /**
     * Store [order] as the robot's cleaning sequence. Captured with the robot idle only, so a busy
     * robot is refused here. Confirmed by reading the sequence back.
     */
    suspend fun saveCleanSequence(order: List<Int>) {
        if (demo) throw MapEditException("The cleaning order can't be saved in demo mode")
        if (_status.value.state in ACTIVE_STATES) {
            throw MapEditException("The robot is busy. Dock it or let it finish first.")
        }
        session.setCleanSequence(order)
        if (parseCleanSequence(session.getCleanSequence().result) != order) {
            throw MapEditException("The robot accepted the cleaning order, but does not report it back.")
        }
        cleanSequenceRefused = false
    }

    suspend fun setFanPower(level: Int) =
        setOneMotorMode("set_custom_mode", session.setCustomMode(level)) { it.copy(fanPower = level) }

    suspend fun setWaterBoxMode(level: Int) =
        setOneMotorMode("set_water_box_custom_mode", session.setWaterBoxCustomMode(level)) { it.copy(waterBoxMode = level) }

    /**
     * Checks the robot's [answer] to a single suction, water or route change. On -10005 the change is
     * sent again as one set_clean_motor_mode with the other two as the robot reports them now (see
     * [motorModesForFallback]); a refusal that can't be retried, or a refused retry, is raised.
     */
    private suspend fun setOneMotorMode(method: String, answer: V1Response, change: (MotorModes) -> MotorModes) {
        val error = answer.error ?: return
        if (answer.errorCode() == PARAM_FORMAT_REFUSED_CODE) {
            refreshStatus()
            fetchMopMode()
        }
        val current = _status.value
        val modes = motorModesForFallback(answer.errorCode(), current.fanPower, current.waterBoxCustomMode, _mopMode.value)
            ?: throw RobotCommandException(method, error)
        val wanted = change(modes)
        setCleanMotorMode(wanted.fanPower, wanted.waterBoxMode, wanted.mopMode)
    }

    suspend fun collectDust(): V1Response = session.appStartCollectDust().requireOk("app_start_collect_dust")
    suspend fun washMop(): V1Response = session.appStartWash().requireOk("app_start_wash")
    suspend fun stopWash(): V1Response = session.appStopWash().requireOk("app_stop_wash")
    suspend fun startDryer(): V1Response = session.appSetDryerStatus(true).requireOk("app_set_dryer_status")

    suspend fun stopDryer(): V1Response = session.appSetDryerStatus(false).requireOk("app_set_dryer_status")

    suspend fun fetchMopMode() {
        runCatching { session.getMopMode() }.getOrNull()
            ?.result?.let { r ->
                val mode = when (r) {
                    is JsonArray -> (r.firstOrNull() as? JsonPrimitive)?.intOrNull
                    is JsonPrimitive -> r.intOrNull
                    else -> null
                }
                if (mode != null) _mopMode.value = mode
            }
    }

    suspend fun setMopMode(mode: Int) {
        setOneMotorMode("set_mop_mode", session.setMopMode(mode)) { it.copy(mopMode = mode) }
        _mopMode.value = mode
    }

    /** Switches suction, water and route in one command, the only way in or out of SmartPlan. */
    suspend fun setCleanMotorMode(fanPower: Int, waterBoxMode: Int, mopMode: Int) {
        session.setCleanMotorMode(fanPower, waterBoxMode, mopMode).requireOk("set_clean_motor_mode")
        // All three go out together, so the next change must start from these, not wait for a status poll.
        _status.update { it.copy(fanPower = fanPower, waterBoxCustomMode = waterBoxMode) }
        _mopMode.value = mopMode
    }

    suspend fun setCleanSequenceType(
        type: Int,
        fanPower: Int,
        waterBoxMode: Int,
        mopMode: Int,
        repeat: Int? = null,
    ) {
        session.setCleanSequenceType(type, fanPower, waterBoxMode, mopMode, repeat)
            .requireOk("app_set_clean_sequence_type")
        _status.update { it.copy(cleanSequenceType = type, fanPower = fanPower, waterBoxCustomMode = waterBoxMode) }
        _mopMode.value = mopMode
    }

    /** The per-room settings the robot holds for the loaded map. */
    suspend fun fetchRoomCleanModes() {
        _roomCleanModes.value = parseCustomizeCleanMode(session.getCustomizeCleanMode().result)
    }

    /**
     * Write per-room settings inside an edit session, as the official app does. Captured with the
     * robot idle only, so a busy robot is refused here. Confirmed by reading the settings back.
     */
    suspend fun saveRoomCleanModes(modes: List<RoomCleanMode>): Unit = mapEditMutex.withLock {
        if (demo) throw MapEditException("Room settings can't be saved in demo mode")
        if (_status.value.state in ACTIVE_STATES) {
            throw MapEditException("The robot is busy. Dock it or let it finish first.")
        }
        session.inEditSession { session.setCustomizeCleanMode(modes) }
        fetchRoomCleanModes()
        if (!roomCleanModesStored(modes, _roomCleanModes.value)) throw MapEditException(ROOM_MODES_NOT_CONFIRMED)
    }

    suspend fun fetchConsumableStatus() {
        _consumableStatus.value = ConsumableStatus.parse(session.getConsumableStatus().result) ?: return
    }


    suspend fun fetchCleanHistory() {
        val ids = fetchCleanSummary()
        val records = mutableListOf<CleanRecord>()
        for (id in ids.take(MAX_HISTORY_RECORDS)) {
            val result = runCatching { session.getCleanRecord(id) }.getOrNull()?.result ?: continue
            parseCleanRecord(result, id)?.let { records += it }
        }
        _cleanHistory.value = records
    }


    /** The steps of one run, or null when the robot has no timeline (older models answer "not recognized"). */
    suspend fun fetchCleanTimeline(record: CleanRecord): List<CleanTimelineStep>? {
        val events = mutableListOf<CleanTimelineEvent>()
        var from = 0
        repeat(MAX_TIMELINE_PAGES) {
            val response = runCatching { session.getCleanDetail(record.beginEpoch, from) }.getOrNull() ?: return null
            if (response.error != null) return null
            val page = CleanTimelineParser.parsePage(response.result) ?: return null
            events += page.events
            if (!page.more || page.num <= 0) {
                return if (events.isEmpty()) null else CleanTimeline.build(events, record.endEpoch)
            }
            from = page.nextFrom
        }
        return if (events.isEmpty()) null else CleanTimeline.build(events)
    }

    suspend fun resetConsumable(field: String) { session.resetConsumable(field) }

    suspend fun findMe() { session.findMe() }


    suspend fun fetchOtaState(): String? = parseOtaState(session.getOtaState().requireOk("get_ota_state").result)

    suspend fun fetchOtaProgress(): Int? = parseOtaProgress(session.getOtaProgress().requireOk("get_ota_progress").result)

    suspend fun startPetSearch() {
        val fresh = session.getStatus() ?: throw IllegalStateException("The robot's current status is unavailable")
        _status.update { it.merge(fresh) }
        if (!fresh.isDockedAndIdle()) {
            throw IllegalStateException("Dock the robot and finish its current task before looking for your pet")
        }
        session.startPetSearch().requireOk("app_start_pet_patrol")
        petSearch.start(petClock.elapsedNow().inWholeMilliseconds)
        _petSearchActive.value = true
        petSearchTimeoutJob?.cancel()
        petSearchTimeoutJob = scope.launch {
            delay(PetSearchTracker.TIMEOUT_MS)
            _petSearchActive.value = petSearch.onTick(petClock.elapsedNow().inWholeMilliseconds)
        }
    }

    suspend fun fetchMatterStatus(): MatterInfo? =
        parseMatterStatus(session.getMatterStatus().requireOk("matter.get_status").result)

    suspend fun requestMatterKey() {
        if (!matterKeyRequestAllowed(fetchMatterStatus()?.state)) {
            throw IllegalStateException("The robot has joined a Matter platform; a new key could end that pairing")
        }
        session.downloadMatterKey().requireOk("matter.dnld_key")
    }

    suspend fun resetMatter() { session.resetMatter().requireOk("matter.reset") }

    suspend fun startRemoteControl() { session.appRcStart() }

    suspend fun moveRemote(velocity: Double, omega: Double, durationMs: Int) {
        session.appRcMove(velocity, omega, durationMs)
    }

    suspend fun stopRemoteControl() { session.appRcEnd() }

    /** Sends the robot to ([x], [y]) in robot millimetres. A refusal is raised, not ignored. */
    suspend fun gotoTarget(x: Int, y: Int) { session.appGotoTarget(x, y).requireOk("app_goto_target") }

    suspend fun cleanZones(zones: List<ZoneRect>) { session.appZonedClean(zones).requireOk("app_zoned_clean") }

    private val mapEditMutex = Mutex()

    /** A furniture draft always starts from a successful fresh robot read, never a cached map. */
    suspend fun loadFurnitureEditor(): FurnitureSnapshot = mapEditMutex.withLock { readFreshFurniture() }

    suspend fun saveFurnitureEdits(baseline: FurnitureSnapshot, draft: List<FurniturePlacement>): FurnitureSnapshot =
        mapEditMutex.withLock {
            commitFurnitureEdits(baseline, draft, ::readFreshFurniture,
                send = { method, params -> session.sendCommandRaw(method, params) })
        }

    private suspend fun readFreshFurniture(): FurnitureSnapshot {
        if (demo) throw MapEditException("Furniture editing is not available in demo mode.")
        val support = fetchFurnitureSupport()
        support.blockedReason?.let { throw MapEditException(it) }
        val statusResult = session.sendCommand("get_status").requireOk("get_status").result
        val statusObject = (if (statusResult is JsonArray) statusResult.singleOrNull() else statusResult) as? JsonObject
            ?: throw MapEditException("Couldn't read the robot's current status. Try refreshing.")
        val fresh = ConsumableJson.decodeFromJsonElement(VacuumStatus.serializer(), statusObject)
        _status.update { it.merge(fresh) }
        if (fresh.state == null || fresh.inCleaning != 0 || fresh.state in ACTIVE_STATES)
            throw MapEditException("Let the robot finish its current task before editing furniture.")
        if (fresh.loadedMapFlag != 0)
            throw MapEditException("Load the saved map before editing furniture.")
        // Do not reuse a previously loaded map list if this request fails or has an unknown shape.
        val response = session.getMultiMapsList().requireOk("get_multi_maps_list")
        val result = response.result
        val objectResult = (if (result is JsonArray) result.singleOrNull() else result) as? JsonObject
        val maps = objectResult?.get("map_info") as? JsonArray
        val onlyMap = maps?.singleOrNull() as? JsonObject
        val mapIndex = (onlyMap?.get("mapFlag") as? JsonPrimitive)?.intOrNull
        mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
        fetchMap()
        val map = editableMap()
        furnitureMapBlocker(map, mapIndex)?.let { throw MapEditException(it) }
        return FurnitureSnapshot(map, support)
    }
    /**
     * Map edit kinds (carpet areas, thresholds) this robot answered with unknown_method since the
     * app started. The editor greys out their tools.
     */
    private val _unsupportedMapEdits = MutableStateFlow<Set<ZoneKind>>(emptySet())
    val unsupportedMapEdits: StateFlow<Set<ZoneKind>> = _unsupportedMapEdits

    /** Why the map can't be edited right now, or null when it can. */
    fun editBlockedReason(
        map: ParsedMap? = _parsedMap.value,
        state: Int? = _status.value.state,
        floorSwitchLoading: Boolean = _floorSwitchLoading.value,
    ): String? = when {
        demo -> "Map editing is not available in demo mode"
        state in ACTIVE_STATES -> "The robot is busy. Dock it or let it finish before editing the map."
        map == null -> "The map has not loaded yet"
        // The map on screen can still be the previous floor's, so edits could land on the wrong map.
        floorSwitchLoading -> MAP_LOADING_MESSAGE
        map.format != MapFormat.LEGACY -> "Map editing is not supported for this robot's map format yet"
        else -> null
    }

    /** Current map, checked to be one this app can edit safely. */
    private fun editableMap(): ParsedMap {
        editBlockedReason()?.let { throw MapEditException(it) }
        return _parsedMap.value ?: throw MapEditException("The map has not loaded yet")
    }

    /**
     * Fetch the map until [check] passes or the attempts run out. The robot rewrites its map after
     * an edit, so the first map after the command can still be the old one.
     */
    private suspend fun awaitMap(check: (ParsedMap) -> Boolean): ParsedMap? {
        repeat(READBACK_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(READBACK_DELAY_MS)
            runCatching { fetchMap() }
            val map = _parsedMap.value
            if (map != null && check(map)) return map
        }
        return null
    }

    /**
     * Write the edited no-go zones, walls, carpets and thresholds. Each category is its own
     * full-set command (save_map, set_carpet_area, app_set_smart_door_sill), sent only when that
     * category changed: whatever a command leaves out is deleted. save_map is refused when the map
     * holds restrictions this app can't write back ([restrictionSaveBlocker]). Succeeds only when a
     * fresh map shows every category as sent.
     *
     * A robot without carpet areas or thresholds answers their command with unknown_method (S7).
     * The other categories are still saved and read back, the kind joins [unsupportedMapEdits], and
     * [UnsupportedMapEditException] says what was not saved.
     *
     * [editedMapIndex] is the map the editor showed. On a robot with several maps, the robot's status is
     * read again first, and nothing is sent if it has since loaded another map (#113).
     */
    suspend fun saveMapEdits(
        noGoZones: List<MapZone>,
        walls: List<VirtualWall>,
        carpets: List<MapZone>,
        thresholds: List<MapZone>,
        editedMapIndex: Int? = null,
        noMopZones: List<MapZone>? = null,
        mopOnlyZones: List<MapZone>? = null,
        cliffZones: List<MapZone>? = null,
    ): Unit = mapEditMutex.withLock {
        val map = editableMap()
        runCatching { fetchRobotFeatureSet() }
        runCatching { fetchFloorMaps() }
        if (!_floorMapsLoaded.value) {
            throw MapEditException("Couldn't read the robot's saved maps, so nothing was saved. Try again.")
        }
        if (_floorMaps.value.size > 1) refreshStatus()
        val mapIndex = saveMapIndex(_floorMaps.value, _status.value.loadedMapFlag)
        mapIndexBlocker(mapIndex)?.let { throw MapEditException(it) }
        val index = mapIndex!!
        mapSwitchedBlocker(editedMapIndex, index)?.let { throw MapEditException(it) }
        val targetNoMop = noMopZones ?: map.noMopZones
        val targetMopOnly = mopOnlyZones ?: map.mopOnlyZones
        val targetCliffs = cliffZones ?: map.cliffZones
        val restrictionsChanged = !restrictionsMatch(map, noGoZones, targetNoMop, walls, targetMopOnly)
        val carpetsChanged = !sameZones(carpets, map.carpetAreas)
        val thresholdsChanged = !sameZones(thresholds, map.thresholds) ||
            thresholds.count { (it.sillMeta?.sillType ?: DOOR_SILL_TYPE_REAL) == DOOR_SILL_TYPE_REAL } !=
            map.thresholds.count { (it.sillMeta?.sillType ?: DOOR_SILL_TYPE_REAL) == DOOR_SILL_TYPE_REAL }
        val cliffsChanged = !sameZones(targetCliffs, map.cliffZones)
        if (!restrictionsChanged && !carpetsChanged && !thresholdsChanged && !cliffsChanged) return@withLock
        if (restrictionsChanged) restrictionSaveBlocker(map, mapIndex)?.let { throw MapEditException(it) }
        val nfs = _robotFeatureSet.value
        val carpetCustomClean = newFeatureBit(nfs, 49)
        val carpetShapes = newFeatureBit(nfs, 119)
        val withCarpetFlags = map.carpetFlagsPresent || carpetCustomClean
        val defaultCarpetFlags = if (carpetCustomClean && !carpetShapes) {
            INHERIT_GLOBAL_CARPET_FLAGS
        } else {
            NEW_RECT_CARPET_FLAGS
        }
        val legacyDoorSillBlocks = supportsCustomDoorSillOnly(nfs)
        val refused = session.inEditSession {
            sendMapEditCategories(
                restrictions = if (restrictionsChanged) suspend {
                    session.saveMap(noGoZones, walls, index, targetNoMop, targetMopOnly)
                } else null,
                carpets = if (carpetsChanged) suspend {
                    session.setCarpetAreas(carpets, index, withCarpetFlags, defaultCarpetFlags)
                } else null,
                thresholds = if (thresholdsChanged) suspend {
                    session.setThresholds(
                        thresholds,
                        index,
                        originalThresholds = map.thresholds,
                        legacyBlocksOnly = legacyDoorSillBlocks,
                    )
                } else null,
                cliffs = if (cliffsChanged) suspend {
                    session.setCliffForbiddenZones(targetCliffs, index)
                } else null,
            )
        }
        if (refused.isNotEmpty()) _unsupportedMapEdits.value = _unsupportedMapEdits.value + refused
        awaitMap { m ->
            val carpetsShown = sameZones(carpets, m.carpetAreas) &&
                m.carpetAreas.count { it.isRoundCarpet } == carpets.count { it.isRoundCarpet }
            restrictionsMatch(m, noGoZones, targetNoMop, walls, targetMopOnly) &&
                (ZoneKind.CARPET in refused || carpetsShown) &&
                (ZoneKind.THRESHOLD in refused || sameZones(thresholds, m.thresholds)) &&
                (ZoneKind.CLIFF in refused || sameZones(targetCliffs, m.cliffZones))
        } ?: throw MapEditException(NOT_CONFIRMED)
        if (refused.isNotEmpty()) {
            val savedOther = restrictionsChanged ||
                (carpetsChanged && ZoneKind.CARPET !in refused) ||
                (thresholdsChanged && ZoneKind.THRESHOLD !in refused) ||
                (cliffsChanged && ZoneKind.CLIFF !in refused)
            throw UnsupportedMapEditException(refused, savedOther)
        }
    }

    /**
     * Split a room along the line A-B (robot mm). The robot is picky about which end comes first
     * (see [splitLineAttempts]), so a refused line is tried once more reversed. A refused split
     * changes nothing. The map must gain a room.
     */
    suspend fun splitRoom(segment: Int, xA: Int, yA: Int, xB: Int, yB: Int): Unit = mapEditMutex.withLock {
        val map = editableMap()
        val before = map.rooms.map { it.id }.toSet()
        if (segment !in before) throw MapEditException("That room is not on the current map")
        val attempts = splitLineAttempts(xA to yA, xB to yB)
        // The official app sent split_segment without start/end_edit_map.
        for ((i, line) in attempts.withIndex()) {
            val (a, b) = line
            try {
                session.splitSegment(segment, a.first, a.second, b.first, b.second)
                break
            } catch (e: RobotCommandException) {
                if (e.code() != SPLIT_FAILED_CODE) throw e
                if (i == attempts.lastIndex) throw splitFailure(e)
                // After refusing a split the robot sends a second, late error for the same
                // request (~10 s later in the capture). Only try again once that has passed.
                delay(SPLIT_RETRY_DELAY_MS)
            }
        }
        awaitMap { m -> (m.rooms.map { it.id }.toSet() - before).isNotEmpty() }
            ?: throw MapEditException(NOT_CONFIRMED)
        runCatching { rooms() }
    }

    /** Merge two neighbouring rooms. The map must lose one of the two ids. */
    suspend fun mergeRooms(segmentA: Int, segmentB: Int): Unit = mapEditMutex.withLock {
        val map = editableMap()
        val before = map.rooms.map { it.id }.toSet()
        if (segmentA == segmentB || segmentA !in before || segmentB !in before) {
            throw MapEditException("Pick two different rooms on the current map")
        }
        // Captured without start/end_edit_map, like split.
        session.mergeSegment(segmentA, segmentB)
        awaitMap { m -> m.rooms.map { it.id }.toSet().let { segmentA !in it || segmentB !in it } }
            ?: throw MapEditException(NOT_CONFIRMED)
        runCatching { rooms() }
    }

    /**
     * Set a room's floor type. Returns false when the command succeeded but this robot's map does
     * not report floor types, so the change could not be confirmed.
     */
    suspend fun setFloorMaterial(segment: Int, material: FloorMaterial, direction: Int?): Boolean =
        mapEditMutex.withLock {
            val map = editableMap()
            if (map.rooms.none { it.id == segment }) throw MapEditException("That room is not on the current map")
            if (direction != null && material != FloorMaterial.WOOD) {
                throw MapEditException("Only wood floors have a direction")
            }
            runCatching { fetchRobotFeatureSet() }
            val includeDirection = _robotFeatureSet.value
                ?.takeIf { it.length >= 8 }
                ?.let { newFeatureBit(it, FLOOR_DIRECTION_FEATURE_BIT) }
                ?: true
            session.inEditSession { session.setSegmentGroundMaterial(segment, material.id, direction, includeDirection) }
            if (map.segmentMaterials.isEmpty()) {
                runCatching { fetchMap() }
                return@withLock false
            }
            awaitMap { m ->
                m.segmentMaterials[segment] == material.id &&
                    (!includeDirection || direction == null || m.segmentMaterialDirections[segment] == direction)
            } ?: throw MapEditException(NOT_CONFIRMED)
            true
        }

    /**
     * Fails when [segment] can't be given a room, so the caller can stop before it creates a cloud
     * room that would be left unused (#33).
     */
    suspend fun checkRoomTable(segment: Int): Unit = mapEditMutex.withLock { readSegmentTable(segment) }

    private suspend fun readSegmentTable(segment: Int): List<SegmentEntry> {
        val map = editableMap()
        if (map.rooms.none { it.id == segment }) throw MapEditException("That room is not on the current map")
        rooms()
        return rawSegmentTable
            ?: throw MapEditException("The robot did not return its room table. Nothing was changed.")
    }

    /**
     * Point [segment] at cloud room [roomId] with name_segment, sending the robot's full table with
     * only this entry changed. The robot may renumber segments in its answer; the check follows
     * that. Confirmed by reading the table back.
     */
    suspend fun assignRoom(segment: Int, roomId: Long, tagId: Int? = null): Unit = mapEditMutex.withLock {
        val table = readSegmentTable(segment)
        val existing = table.find { it.segment == segment }
        val entry = SegmentEntry(segment, roomId.toString(), tagId ?: existing?.tagId ?: NEW_SEGMENT_TAG)
        val resp = session.nameSegment(table.filter { it.segment != segment } + entry)
        val finalSegment = parseSegmentRenumbering(resp.result)[segment] ?: segment
        // The table can lag the robot's answer by a moment, so look a few times before giving up.
        var confirmed = false
        for (attempt in 0 until 3) {
            if (attempt > 0) delay(STATUS_READBACK_DELAY_MS)
            rooms()
            confirmed = rawSegmentTable?.find { it.segment == finalSegment }?.roomId == roomId.toString()
            if (confirmed) break
        }
        if (!confirmed) throw MapEditException(NOT_CONFIRMED)
    }

    /** Why the robot's saved maps can't be renamed, deleted or rebuilt right now, or null. */
    fun mapManageBlockedReason(state: Int? = _status.value.state): String? = when {
        demo -> "Managing maps is not available in demo mode"
        state in ACTIVE_STATES -> "The robot is busy. Dock it or let it finish first."
        else -> null
    }

    /** A fresh map list that holds [mapFlag], or an error saying why not. */
    private suspend fun requireFloorMap(mapFlag: Int): FloorMap {
        mapManageBlockedReason()?.let { throw MapEditException(it) }
        runCatching { fetchFloorMaps() }
        if (!_floorMapsLoaded.value) throw MapEditException("Couldn't read the robot's saved maps. Nothing was changed.")
        return _floorMaps.value.find { it.mapFlag == mapFlag }
            ?: throw MapEditException("That map is no longer on the robot")
    }

    /** Rename a saved map. Confirmed by reading the map list back. */
    suspend fun renameFloorMap(mapFlag: Int, name: String): Unit = mapEditMutex.withLock {
        val clean = name.trim()
        mapNameBlocker(clean)?.let { throw MapEditException(it) }
        requireFloorMap(mapFlag)
        session.nameMultiMap(mapFlag, clean)
        fetchFloorMaps()
        val saved = _floorMaps.value.find { it.mapFlag == mapFlag }?.name
        if (saved != clean) throw MapEditException(NOT_CONFIRMED)
    }

    /**
     * Delete a saved map. The robot forgets its rooms and everything drawn on it; room names stay
     * on the server but no longer point anywhere. Confirmed by the map leaving the list.
     */
    suspend fun deleteFloorMap(mapFlag: Int): Unit = mapEditMutex.withLock {
        requireFloorMap(mapFlag)
        session.deleteMap(mapFlag)
        fetchFloorMaps()
        if (_floorMaps.value.any { it.mapFlag == mapFlag }) throw MapEditException(NOT_CONFIRMED)
        _parsedMap.value = null
        _mapBytes.value = null
        _rooms.value = emptyList()
        rawSegmentTable = null
    }

    /**
     * Replace [mapFlag]'s on-robot backup with the map as it is now. Confirmed by the backup's time
     * changing in the map list; it is the robot's clock, so it is compared with the old time.
     */
    suspend fun backupFloorMap(mapFlag: Int): Unit = mapEditMutex.withLock {
        val before = requireFloorMap(mapFlag).backupAt
        session.backupMap(mapFlag)
        fetchFloorMaps()
        val after = _floorMaps.value.find { it.mapFlag == mapFlag }?.backupAt
        if (after == null || after == before) throw MapEditException(NOT_CONFIRMED)
    }

    /**
     * Put [mapFlag] back to its on-robot backup. Everything changed on the map since the backup is
     * lost. Only for the loaded map, the case that was captured. Confirmed by the map's saved time
     * changing, as it did right after the robot's "ok" in the capture.
     */
    suspend fun restoreFloorMapBackup(mapFlag: Int): Unit = mapEditMutex.withLock {
        val floor = requireFloorMap(mapFlag)
        if (floor.backupAt == null) throw MapEditException("This map has no backup on the robot yet")
        if (mapFlag != currentFloorFlag.value) throw MapEditException("Load this map first, then restore its backup")
        session.restoreMapBackup(mapFlag)
        var restored = false
        for (attempt in 0 until STATUS_READBACK_ATTEMPTS) {
            if (attempt > 0) delay(STATUS_READBACK_DELAY_MS)
            runCatching { fetchFloorMaps() }
            val savedAt = _floorMaps.value.find { it.mapFlag == mapFlag }?.savedAt
            restored = savedAt != null && savedAt != floor.savedAt
            if (restored) break
        }
        if (!restored) throw MapEditException(NOT_CONFIRMED)
        runCatching { refreshStatus() }
        rawSegmentTable = null
        runCatching { fetchMap() }
        runCatching { rooms() }
    }

    /**
     * Send the robot out to map the home from its dock, while the robot has room for another map
     * (captured with none left on a one-map robot, and with 2 of 4). The new map is kept only
     * once [saveNewMap] stores it.
     */
    suspend fun startMapping(): Unit = mapEditMutex.withLock {
        mapManageBlockedReason()?.let { throw MapEditException(it) }
        runCatching { fetchFloorMaps() }
        if (!_floorMapsLoaded.value) throw MapEditException("Couldn't read the robot's saved maps. Nothing was started.")
        val max = _maxFloorMaps.value ?: 1
        if (_floorMaps.value.size >= max) {
            throw MapEditException(
                if (max <= 1) "The robot still has a saved map. Delete it first to map the home again."
                else "The robot already holds $max maps, its limit. Delete one first."
            )
        }
        session.startBuildMap()
    }

    /**
     * Turn multi-level maps on or off. Turning them off keeps only [keepMapFlag] and the robot
     * deletes every other saved map (captured). Confirmed by status and the map list.
     */
    suspend fun setMultiLevel(enabled: Boolean, keepMapFlag: Int?): Unit = mapEditMutex.withLock {
        mapManageBlockedReason()?.let { throw MapEditException(it) }
        runCatching { refreshStatus() }
        val lab = _status.value.labStatus
            ?: throw MapEditException("The robot didn't report its map settings. Nothing was changed.")
        if (enabled) {
            // 3, what the official app sent. From 0 (map saving off) the multi-level bit alone
            // was refused with -10005 (issue #17).
            session.setLabStatus(lab or LAB_STATUS_MAP_SAVING or LAB_STATUS_MULTI_LEVEL, reserveMap = null)
            // The official app followed this with manual map selection.
            session.setSwitchMapMode(SWITCH_MAP_MODE_MANUAL)
        } else {
            runCatching { fetchFloorMaps() }
            if (!_floorMapsLoaded.value) throw MapEditException("Couldn't read the robot's saved maps. Nothing was changed.")
            val keep = keepMapFlag ?: _floorMaps.value.singleOrNull()?.mapFlag
                ?: throw MapEditException("Pick the map to keep")
            if (_floorMaps.value.none { it.mapFlag == keep }) throw MapEditException("That map is no longer on the robot")
            session.setLabStatus(lab and LAB_STATUS_MULTI_LEVEL.inv(), reserveMap = keep)
        }
        if (!awaitStatus { it.multiLevelEnabled == enabled }) throw MapEditException(NOT_CONFIRMED)
        runCatching { fetchFloorMaps() }
        if (!enabled) {
            rawSegmentTable = null
            runCatching { fetchMap() }
            runCatching { rooms() }
        }
    }

    /**
     * Turn on map saving for a robot that reports it off, which is how a robot starts out when it
     * never met the official app. Until then it refuses to store a map. Confirmed by status.
     */
    suspend fun enableMapSaving(): Unit = mapEditMutex.withLock {
        mapManageBlockedReason()?.let { throw MapEditException(it) }
        enableMapSavingLocked()
    }

    private suspend fun enableMapSavingLocked() {
        runCatching { refreshStatus() }
        val lab = _status.value.labStatus
            ?: throw MapEditException("The robot didn't report its map settings. Nothing was changed.")
        if (lab and LAB_STATUS_MAP_SAVING != 0) return
        session.setLabStatus(lab or LAB_STATUS_MAP_SAVING, reserveMap = null)
        if (!awaitStatus { it.mapSavingEnabled == true }) throw MapEditException(NOT_CONFIRMED)
    }

    /** Recognise the floor automatically, or pick the map by hand. Confirmed by status. */
    suspend fun setSmartMapSwitching(smart: Boolean): Unit = mapEditMutex.withLock {
        mapManageBlockedReason()?.let { throw MapEditException(it) }
        val mode = if (smart) SWITCH_MAP_MODE_SMART else SWITCH_MAP_MODE_MANUAL
        session.setSwitchMapMode(mode)
        if (!awaitStatus { it.switchMapMode == mode }) throw MapEditException(NOT_CONFIRMED)
    }

    /** Status caught up 1-2 s after the robot's "ok" in the capture, so poll briefly. */
    private suspend fun awaitStatus(check: (VacuumStatus) -> Boolean): Boolean {
        repeat(STATUS_READBACK_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(STATUS_READBACK_DELAY_MS)
            runCatching { refreshStatus() }
            if (check(_status.value)) return true
        }
        return false
    }

    /**
     * Save the map the robot just built as a new saved map, as the official app does after a
     * mapping run is stopped. Confirmed by a new entry in the map list.
     */
    suspend fun saveNewMap(): Unit = mapEditMutex.withLock {
        mapManageBlockedReason()?.let { throw MapEditException(it) }
        if (!unsavedMapPresent.value) throw MapEditException("There is no new map to save")
        runCatching { fetchFloorMaps() }
        val before = _floorMaps.value.map { it.mapFlag }.toSet()
        // With map saving off the robot answers manual_segment_map with "The Lab Status is disable".
        if (_status.value.mapSavingEnabled == false) enableMapSavingLocked()
        // Not seen on a robot: whether a map built while map saving was off is still there once
        // it is on, so only ask for the save if the robot still reports the unsaved map.
        val stillUnsaved = _status.value.unsavedMapPresent
        if (stillUnsaved) session.saveNewMap()
        fetchFloorMaps()
        val added = _floorMaps.value.map { it.mapFlag }.toSet() - before
        if (added.isEmpty()) throw MapEditException(if (stillUnsaved) NOT_CONFIRMED else MAP_NOT_KEPT)
        runCatching { refreshStatus() }
        rawSegmentTable = null
        runCatching { fetchMap() }
        runCatching { rooms() }
    }

    // Cached per repository instance (one per robot session) once read, since it does not change
    // for a given robot's account binding. null means not yet read.
    private var serverTimerPreferred: Boolean? = null

    /**
     * Whether this robot expects get/set/upd/del_server_timer instead of legacy get/set/upd/del_timer,
     * decided the same way the official app decides it; see [usesServerTimer]. Defaults to legacy,
     * the long-established fallback, when the robot's answer can't be read. A write that comes back
     * `-10005` is still handled as a one-off protocol switch by the caller, since a robot can be more
     * lenient than this flag promises.
     */
    private suspend fun prefersServerTimer(): Boolean {
        serverTimerPreferred?.let { return it }
        val detected = runCatching { session.getInitStatus() }.getOrNull()
            ?.result?.let { usesServerTimer(it) } ?: false
        serverTimerPreferred = detected
        return detected
    }

    private fun RobotCommandException.isTimerTypeMismatch(): Boolean = isTimerTypeError(error)

    /** The day a one-time schedule at [hour]:[minute] runs on, in the phone's own timezone. */
    private fun nextOccurrence(hour: Int, minute: Int): TimerDate =
        nextTimerDate(nowEpochSeconds().toLong(), TimeZone.currentSystemDefault(), hour, minute)

    /** A server_timer id is a millisecond timestamp, confirmed live; legacy ones are second-based. */
    private fun newTimerId(useServerTimer: Boolean): String =
        if (useServerTimer) (nowEpochSeconds().toLong() * 1000 + kotlin.random.Random.nextInt(1000)).toString() else nowEpochSeconds().toString()

    private suspend fun saveTimerEntry(
        useServerTimer: Boolean,
        id: String,
        cron: String,
        enabled: Boolean,
        settings: TimerSettings,
    ) {
        if (useServerTimer) {
            val existing = session.getServerTimer().also { it.requireOk("get_server_timer") }.result
            if (nativeTimerState(existing, id) != "Missing") throw ScheduleException("Native timer ID already exists or could not be checked. No timer was overwritten.")
            // The robot refuses a server_timer entry that leaves any field out ("Param error"); the
            // official app always sends every one, so what the schedule leaves open is filled in.
            session.setServerTimer(id, cron, settings.completedForServerTimer()).requireOk("set_server_timer")
        } else {
            session.setTimer(id, enabled = enabled, cron = cron, settings = settings).requireOk("set_timer")
        }
    }

    private val scheduleWrites = Mutex()
    private suspend fun <T> scheduleWrite(action: suspend () -> T): T {
        if (!scheduleWrites.tryLock()) throw ScheduleException("A schedule save is already in progress. No additional write was sent.")
        try { return action() }
        catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            throw ScheduleException("Schedule request timed out. Its final state is unconfirmed; refresh before retrying. No automatic retry was sent.")
        } finally { scheduleWrites.unlock() }
    }

    private val scheduleEnablement by lazy {
        ScheduleEnablement(
            readJobs = { requireNotNull(scheduleMirror).list(duid) },
            writeJob = { job, patch -> requireNotNull(scheduleMirror).update(duid, job.id, patch) },
            readTimers = { session.getServerTimer().also { it.requireOk("get_server_timer") }.result },
            writeTimer = { name, enabled -> session.updServerTimer(name, enabled).requireOk("upd_server_timer") },
        )
    }

    /** Only an unavailable collection permits legacy fallback; an empty jobs list does not. */
    suspend fun fetchTimers() {
        _timers.value = loadScheduleList(
            readJobs = if (scheduleMirror != null && !demo) ({
                val jobs = scheduleMirror.list(duid).map { it.toCleanTimer() }
                // A legacy-protocol robot keeps its own timers that no server job mirrors; list them too.
                listWithRobotTimers(jobs, _timers.value) {
                    if (prefersServerTimer()) emptyList()
                    else session.getTimer().also { it.requireOk("get_timer") }.let { parseTimerList(it.result) }
                }
                    .sortedWith(compareBy<CleanTimer> { it.hour }.thenBy { it.minute }.thenBy { it.id })
            }) else null,
            readLegacy = {
                val resp = session.getTimer()
                resp.requireOk("get_timer")
                parseTimerList(resp.result)
            },
        )
    }

    suspend fun nativeScheduleState(timer: CleanTimer): String {
        val job = timer.serverJob ?: return "Not checked"
        val name = job.nativeName ?: return "No native timer reference"
        val reply = session.getServerTimer()
        reply.requireOk("get_server_timer")
        return nativeTimerState(reply.result, name)
    }

    /** Server schedules whose robot timer is gone (for example after re-pairing); empty when the robot cannot say. */
    suspend fun missingNativeTimers(timers: List<CleanTimer>): List<CleanTimer> {
        val linked = timers.filter { !it.serverJob?.nativeName.isNullOrBlank() }
        if (linked.isEmpty()) return emptyList()
        val reply = runCatching { session.getServerTimer() }.getOrNull()?.takeIf { it.error == null } ?: return emptyList()
        return linked.filter { nativeTimerState(reply.result, requireNotNull(it.serverJob?.nativeName)) == "Missing" }
    }

    /** Puts back a server schedule's robot timer that went missing (for example after re-pairing), then verifies it. */
    suspend fun restoreNativeTimer(timer: CleanTimer): String = scheduleWrite {
        val job = timer.serverJob ?: throw ScheduleException("This is not a server schedule.")
        val mirror = scheduleMirror ?: throw ScheduleException("Server schedules are unavailable; nothing was restored.")
        NativeTimerRestoration(
            readJobs = { mirror.list(duid) },
            readTimers = { session.getServerTimer().also { it.requireOk("get_server_timer") }.result },
            createTimer = { name, cron, settings ->
                session.setServerTimer(name, cron, parseTimerSettings(settings).copy(serverTimerId = null).completedForServerTimer())
                    .requireOk("set_server_timer")
            },
            writeTimer = { name, enabled -> session.updServerTimer(name, enabled).requireOk("upd_server_timer") },
            writeJob = { current, patch -> mirror.update(duid, current.id, patch) },
            isRefusal = { it is RobotCommandException },
        ).restore(job).also { runCatching { fetchTimers() } }
    }

    suspend fun createTimer(hour: Int, minute: Int, weekdays: Set<Int>, settings: TimerSettings = TimerSettings(), once: Boolean = false): CleanTimer =
        scheduleWrite { createTimerInternal(hour, minute, weekdays, settings, once) }

    private suspend fun createTimerInternal(
        hour: Int,
        minute: Int,
        weekdays: Set<Int>,
        settings: TimerSettings = TimerSettings(),
        once: Boolean = false,
    ): CleanTimer {
        val date = if (once) nextOccurrence(hour, minute) else null
        val cron = buildCron(minute, hour, if (once) emptySet() else weekdays, date)
        val jobsSupported = if (scheduleMirror == null || demo) false else try {
            scheduleMirror.list(duid)
            true
        } catch (e: DeviceApiException) {
            if (e.responseCode != 404 && e.responseCode != 405) throw e
            false
        }
        var useServerTimer = prefersServerTimer() && jobsSupported
        var id = newTimerId(useServerTimer)
        try {
            saveTimerEntry(useServerTimer, id, cron, enabled = true, settings = settings)
        } catch (e: RobotCommandException) {
            if (!e.isTimerTypeMismatch() || !jobsSupported) throw e
            useServerTimer = !useServerTimer
            serverTimerPreferred = useServerTimer
            id = newTimerId(useServerTimer)
            saveTimerEntry(useServerTimer, id, cron, enabled = true, settings = settings)
        }
        val newWeekdays = if (once) emptySet() else weekdays
        var timerSettings = settings
        var timerId = id
        if (useServerTimer) {
            timerSettings = settings.completedForServerTimer().copy(serverTimerId = id)
            timerId = createCloudRecord(id, minute, hour, newWeekdays, date, timerSettings)
            val confirmed = requireNotNull(scheduleMirror).list(duid).singleOrNull { it.id == timerId }
                ?: throw ScheduleException("Native timer was created but the server job could not be confirmed. Refresh; do not repeat creation.")
            fetchTimers()
            return confirmed.toCleanTimer()
        }

        val timer = CleanTimer(
            id = timerId, enabled = true, hour = hour, minute = minute,
            weekdays = newWeekdays, settings = timerSettings, date = date,
        )
        if (jobsSupported) {
            fetchTimers()
            return _timers.value.singleOrNull { it.id == timer.id } ?: timer
        }
        _timers.value = _timers.value + timer
        return timer
    }

    /**
     * Adds the cloud's record of the server_timer schedule [robotId] just saved on the robot, and
     * returns the record's own id. Without it the official app deletes the robot's schedule as a
     * stray, and this app's list, which reads the records, would not show it. If the record cannot
     * be confirmed, preserve the native entry and report the partial save for explicit recovery.
     */
    private suspend fun createCloudRecord(
        robotId: String,
        minute: Int,
        hour: Int,
        weekdays: Set<Int>,
        date: TimerDate?,
        settings: TimerSettings,
    ): String {
        val mirror = scheduleMirror ?: return robotId
        val body = mirrorJobBody(
            cron = mirrorCron(minute, hour, weekdays, date),
            enabled = true,
            repeated = date == null,
            settings = settings,
            robotId = robotId,
            forCreate = true,
        )
        return ServerJobCreation(
            readTimers = { session.getServerTimer().also { it.requireOk("get_server_timer") }.result },
            createJob = { mirror.create(duid, it) },
            readJobs = { mirror.list(duid) },
        ).confirm(robotId, body).id
    }

    /** Rewrites the cloud record [jobId] of a server_timer schedule to match what the robot now holds. */
    private suspend fun updateCloudRecord(
        jobId: String,
        robotId: String,
        minute: Int,
        hour: Int,
        weekdays: Set<Int>,
        date: TimerDate?,
        enabled: Boolean,
        settings: TimerSettings,
    ) {
        val mirror = scheduleMirror ?: return
        mirror.update(
            duid,
            jobId,
            mirrorJobBody(
                cron = mirrorCron(minute, hour, weekdays, date),
                enabled = enabled,
                repeated = date == null,
                settings = settings.completedForServerTimer(),
                robotId = robotId,
                forCreate = false,
            ),
        )
    }

    /**
     * The id to send the robot for [timer]: its own id normally, but [TimerSettings.serverTimerId]
     * instead when set, since that means [timer] was read back as the official app's HTTP-side
     * mirror of a server_timer schedule, whose own id belongs to that mirror, not the robot.
     */
    private fun robotId(timer: CleanTimer, useServerTimer: Boolean): String =
        if (useServerTimer) timer.settings.serverTimerId ?: timer.id else timer.id

    /**
     * Server jobs are patched without recreating native entries or changing enablement unless
     * explicitly requested. Legacy-only records retain their protocol-specific edit path.
     */
    suspend fun updateTimer(
        timer: CleanTimer, hour: Int, minute: Int, weekdays: Set<Int>, settings: TimerSettings,
        once: Boolean = false, settingsChanged: Boolean = true, timingChanged: Boolean = true,
        enabled: Boolean = timer.enabled,
    ): CleanTimer = scheduleWrite {
        val job = timer.serverJob
        if (job != null) {
            val date = if (once) {
                if (timer.date != null && hour == timer.hour && minute == timer.minute) timer.date
                else nextTimerDate(nowEpochSeconds().toLong(),
                    if (job.timezone.isBlank()) TimeZone.currentSystemDefault() else TimeZone.of(job.timezone), hour, minute)
            } else null
            val patch = serverJobEditPatch(timer, hour, minute, weekdays, settings, once, date, settingsChanged, timingChanged)
            val sync = enabled != timer.enabled
            val combined = if (sync) JsonObject(patch + ("enabled" to JsonPrimitive(enabled))) else patch
            val saved = scheduleEnablement.save(job, combined, sync).toCleanTimer()
            _timers.value = _timers.value.map { if (it.id == saved.id) saved else it }
            saved
        } else updateTimerInternal(timer, hour, minute, weekdays, settings, once)
    }

    private suspend fun updateTimerInternal(
        timer: CleanTimer,
        hour: Int,
        minute: Int,
        weekdays: Set<Int>,
        settings: TimerSettings,
        once: Boolean = false,
    ): CleanTimer {
        val date = if (once) nextOccurrence(hour, minute) else null
        val newWeekdays = if (once) emptySet() else weekdays
        val cron = buildCron(minute, hour, newWeekdays, date)
        // A legacy-view record without a native name must use its legacy ID, even on a
        // model whose feature flag advertises server_timer (the old-server fallback case).
        val useServerTimer = timer.settings.serverTimerId != null
        val id = robotId(timer, useServerTimer)
        // The new settings come from the edit dialog's own choices, which know nothing of the
        // mirror link; carry it forward so a second edit can still find the real robot-side id.
        val newSettings = settings.copy(serverTimerId = timer.settings.serverTimerId, segments = settings.segments ?: timer.settings.segments, mapIndex = timer.settings.mapIndex, cleanMop = timer.settings.cleanMop)
        if (useServerTimer) session.delServerTimer(id).requireOk("del_server_timer")
        else session.delTimer(id).requireOk("del_timer")
        replaceLegacySchedule(
            replace = {
                saveTimerEntry(useServerTimer, id, cron, enabled = timer.enabled, settings = newSettings)
                if (useServerTimer && !timer.enabled) session.updServerTimer(id, false).requireOk("upd_server_timer")
            },
            restore = {
                val oldCron = buildCron(timer.minute, timer.hour, timer.weekdays, timer.date)
                saveTimerEntry(useServerTimer, id, oldCron, enabled = timer.enabled, settings = timer.settings)
                if (useServerTimer && !timer.enabled) session.updServerTimer(id, false).requireOk("upd_server_timer")
            },
        )

        if (useServerTimer) {
            updateCloudRecord(timer.id, id, minute, hour, newWeekdays, date, timer.enabled, newSettings)
        }
        val updated = timer.copy(
            hour = hour, minute = minute, weekdays = newWeekdays, settings = newSettings, date = date,
        )
        _timers.value = _timers.value.map { if (it.id == timer.id) updated else it }
        return updated
    }

    suspend fun toggleTimer(timer: CleanTimer) = scheduleWrite {
        val job = timer.serverJob
        if (job != null) {
            val saved = scheduleEnablement.save(job,
                JsonObject(mapOf("enabled" to JsonPrimitive(!timer.enabled))), true).toCleanTimer()
            _timers.value = _timers.value.map { if (it.id == saved.id) saved else it }
        } else toggleLegacyTimer(timer)
    }

    private suspend fun toggleLegacyTimer(timer: CleanTimer) {
        val updated = timer.copy(enabled = !timer.enabled)
        // A legacy-view record without a native name must use its legacy ID, even on a
        // model whose feature flag advertises server_timer (the old-server fallback case).
        val useServerTimer = timer.settings.serverTimerId != null
        val id = robotId(timer, useServerTimer)
        if (useServerTimer) {
            session.updServerTimer(id, updated.enabled).requireOk("upd_server_timer")
            updateCloudRecord(
                timer.id, id, timer.minute, timer.hour, timer.weekdays, timer.date, updated.enabled, timer.settings,
            )
        } else {
            session.updTimer(id, updated.enabled).requireOk("upd_timer")
        }
        _timers.value = _timers.value.map { if (it.id == timer.id) updated else it }
    }

    suspend fun deleteTimer(timer: CleanTimer) = scheduleWrite {
        val job = timer.serverJob
        if (job != null) {
            ServerJobDeletion(
                readJobs = { requireNotNull(scheduleMirror).list(duid) },
                readTimers = { session.getServerTimer().also { it.requireOk("get_server_timer") }.result },
                deleteTimer = { session.delServerTimer(it).requireOk("del_server_timer") },
                deleteJob = { requireNotNull(scheduleMirror).delete(duid, it) },
            ).delete(job)
            _timers.value = _timers.value.filter { it.id != timer.id }
        } else deleteLegacyTimer(timer)
    }

    private suspend fun deleteLegacyTimer(timer: CleanTimer) {
        // A legacy-view record without a native name must use its legacy ID, even on a
        // model whose feature flag advertises server_timer (the old-server fallback case).
        val useServerTimer = timer.settings.serverTimerId != null
        val id = robotId(timer, useServerTimer)
        if (useServerTimer) {
            session.delServerTimer(id).requireOk("del_server_timer")
            scheduleMirror?.delete(duid, timer.id)
        } else {
            session.delTimer(id).requireOk("del_timer")
        }
        _timers.value = _timers.value.filter { it.id != timer.id }
    }

    // Each read stands alone: a Qrevo answers the volume as [45], the LED as [1] and the carpet mode
    // as [{...}], and one read that threw used to skip every read after it.
    suspend fun fetchRobotSettings() {
        suspend fun read(key: String?, ask: suspend () -> V1Response): Int? =
            runCatching { ask().result.asAnswerInt(key) }.getOrNull()

        read(null) { session.getSoundVolume() }
            ?.let { _robotSettings.update { s -> s.copy(volume = it) } }
        read("lock_status") { session.getChildLock() }
            ?.let { _robotSettings.update { s -> s.copy(childLock = it == 1) } }
        read("led_status") { session.getLedStatus() }
            ?.let { _robotSettings.update { s -> s.copy(ledEnabled = it == 1) } }
        read("carpet_clean_mode") { session.getCarpetCleanMode() }
            ?.let { _robotSettings.update { s -> s.copy(carpetMode = it, carpetDynamicLiftSeen = s.carpetDynamicLiftSeen || it == CARPET_MODE_DYNAMIC_LIFT) } }
        read(null) { session.getCameraStatus() }
            ?.let { _robotSettings.update { s -> s.copy(cameraStatus = it) } }
    }

    private suspend fun updateCameraStatus(transform: (Int) -> Int) {
        val current = session.getCameraStatus().result.asAnswerInt(null)
            ?: _robotSettings.value.cameraStatus
            ?: throw IllegalStateException("Camera status is not available on this robot")
        val next = transform(current)
        session.setCameraStatus(next).requireOk("set_camera_status")
        _robotSettings.update { it.copy(cameraStatus = next) }
    }

    suspend fun setPetModeEnabled(enabled: Boolean) =
        updateCameraStatus { withPetModeEnabled(it, enabled) }

    suspend fun setObstaclePhotosEnabled(enabled: Boolean, grantPrivacyConsent: Boolean = false) =
        updateCameraStatus { withObstaclePhotosEnabled(it, enabled, grantPrivacyConsent) }

    suspend fun setPetSnapsEnabled(enabled: Boolean) =
        updateCameraStatus { withPetSnapshotEnabled(it, enabled) }

    // The screen only changes once the robot has said ok, so a refused change is not shown as if it
    // had been applied (#32).
    suspend fun setVolume(volume: Int) {
        session.setSoundVolume(volume).requireOk(CHANGE_SOUND_VOLUME)
        _robotSettings.update { it.copy(volume = volume) }
    }

    // Read back after the ok, so the switch shows what the robot holds; the tapped value stands in if
    // the read fails.
    suspend fun setChildLock(locked: Boolean) {
        session.setChildLock(locked).requireOk(SET_CHILD_LOCK_STATUS)
        val held = runCatching { session.getChildLock().result.asAnswerInt("lock_status") }.getOrNull()
        _robotSettings.update { it.copy(childLock = held?.let { v -> v == 1 } ?: locked) }
    }

    suspend fun setLed(enabled: Boolean) {
        session.setLedStatus(enabled).requireOk("set_led_status")
        _robotSettings.update { it.copy(ledEnabled = enabled) }
    }

    suspend fun setCarpetMode(mode: Int) {
        try {
            session.setCarpetCleanMode(mode).requireOk("set_carpet_clean_mode")
        } catch (e: RobotCommandException) {
            // A bad value is remembered for the picker; other refusals (-10007 invalid status) can depend on the moment.
            if (e.code() == CARPET_MODE_REFUSED_CODE) _robotSettings.update { it.copy(carpetModesRefused = it.carpetModesRefused + mode) }
            throw e
        }
        _robotSettings.update { it.copy(carpetMode = mode, carpetModesRefused = it.carpetModesRefused - mode) }
    }

    private val _betaFeatures = MutableStateFlow<List<BetaFeatureState>>(emptyList())
    val betaFeatures: StateFlow<List<BetaFeatureState>> = _betaFeatures

    private val _betaFeaturesLoading = MutableStateFlow(false)
    val betaFeaturesLoading: StateFlow<Boolean> = _betaFeaturesLoading

    /** Null when the robot did not reply at all, so a read that timed out is not mistaken for an answer. */
    private suspend fun readBetaFeature(def: BetaFeatureDef): BetaFeatureState? {
        val resp = runCatching {
            def.settingName?.let { session.getRobotSetting(it) } ?: session.sendCommand(def.getMethod)
        }.getOrNull() ?: return null
        val parsed = parseFeatureReply(def, resp.result)
        return BetaFeatureState(
            def = def,
            value = parsed?.value,
            key = parsed?.key,
            // A field of a larger reply (get_status) keeps only that field, not the whole status.
            raw = if (def.readKey != null && parsed != null) parsed.value.toString() else resp.result?.toString() ?: resp.error?.toString(),
            answered = resp.error == null,
            reply = parsed?.reply,
        )
    }

    /** The definitions the last read went through to the end; null until one has. */
    private var betaFeatureDefsRead: List<BetaFeatureDef>? = null

    /**
     * Whether [defs] still has to be read: nothing answered yet, or the list changed since the last
     * full read, as it does when the robot's own feature flags arrive after the server's.
     */
    fun betaFeaturesNeedReading(defs: List<BetaFeatureDef>): Boolean =
        _betaFeatures.value.isEmpty() || defs != betaFeatureDefsRead

    /** Stops at the first option the robot does not reply to, so an offline robot costs one timeout, not one per option. */
    suspend fun fetchBetaFeatures(defs: List<BetaFeatureDef>) {
        _betaFeaturesLoading.value = true
        try {
            val states = mutableListOf<BetaFeatureState>()
            var complete = true
            for (def in betaReadOrder(defs)) {
                val state = readBetaFeature(def)
                if (state == null) {
                    complete = false
                    break
                }
                if (state.answered && state.toggleable) states += state
            }
            // Shown in the list's own order, not the order they were read in.
            _betaFeatures.value = states.sortedBy { defs.indexOf(it.def) }.withoutReplaced()
            if (complete) betaFeatureDefsRead = defs
        } finally {
            _betaFeaturesLoading.value = false
        }
    }

    /** Which [betaSetParamCandidates] shape each option last accepted, so later toggles send one write. */
    private val betaSetAcceptedShape = mutableMapOf<String, Int>()

    /**
     * Tries each parameter shape until the robot stops refusing the shape, starting with the one it took
     * last time, then reads the option back so the screen shows what the robot holds. Throws the robot's
     * refusal, if any, after that.
     */
    suspend fun setBetaFeature(id: String, on: Boolean) = writeBetaFeature(id, if (on) 1 else 0)

    /** Writes one value of a multi-choice option, then reads it back so the screen shows what the robot holds. */
    suspend fun setBetaChoice(id: String, value: Int) = writeBetaFeature(id, value)

    private suspend fun writeBetaFeature(id: String, value: Int) {
        val current = _betaFeatures.value.firstOrNull { it.def.id == id } ?: return
        val method: String
        val sent: V1Response?
        val name = current.def.settingName
        if (name != null) {
            method = "app_set_robot_setting"
            sent = session.setRobotSetting(name, value)
        } else {
            method = current.def.setMethod
            val candidates = featureSetParamCandidates(current, value)
            var last: V1Response? = null
            for (i in betaSetTryOrder(candidates.size, betaSetAcceptedShape[id])) {
                last = session.sendCommandRaw(method, candidates[i])
                if (last.error == null) betaSetAcceptedShape[id] = i
                if (last.error?.get("code")?.jsonPrimitive?.intOrNull !in BetaShapeRefusalCodes) break
            }
            sent = last
        }
        // Read back before requireOk on purpose: a refused write still refreshes the row with the robot's real value.
        refreshBetaFeature(current.def)
        sent?.requireOk(method)
    }

    private suspend fun refreshBetaFeature(def: BetaFeatureDef) {
        readBetaFeature(def)?.takeIf { it.answered && it.toggleable }?.let { updated ->
            _betaFeatures.update { list -> list.map { if (it.def.id == def.id) updated else it } }
        }
    }

    suspend fun fetchDockSettings() {
        _dockSettings.value = DockSettings()
        val wash = runCatching { session.getWashTowelMode().requireOk("get_wash_towel_mode").result as? JsonObject }.getOrNull()
        _dockSettings.update { it.copy(washMode = (wash?.get("wash_mode") as? JsonPrimitive)?.intOrNull) }
        val frequency = runCatching { parseSmartWashSettings(session.getSmartWashParams().requireOk("get_smart_wash_params").result) }.getOrNull()
        _dockSettings.update { it.copy(smartWash = frequency) }
        val empty = runCatching { session.getDustCollectionMode().requireOk("get_dust_collection_mode").result as? JsonObject }.getOrNull()
        _dockSettings.update { it.copy(autoEmptyMode = (empty?.get("mode") as? JsonPrimitive)?.intOrNull) }
        val dryer = runCatching { session.getDryerSetting().requireOk("app_get_dryer_setting").result as? JsonObject }.getOrNull()
        (dryer?.get("status") as? JsonPrimitive)?.intOrNull?.let { status ->
            val seconds = ((dryer["on"] as? JsonObject)?.get("dry_time") as? JsonPrimitive)?.intOrNull
            _dockSettings.update { it.copy(mopDrying = status == 1, dryTimeSeconds = seconds, dryerAnswer = dryer) }
        }
        // The read answers {"wash_water_temperature": n}, where the setter takes {"values": n}.
        val temperature = runCatching { session.getWashWaterTemperature().requireOk("get_wash_water_temperature").result as? JsonObject }.getOrNull()
        _dockSettings.update { it.copy(washWaterTemperature = (temperature?.get("wash_water_temperature") as? JsonPrimitive)?.intOrNull) }
    }

    suspend fun setMopDrying(enabled: Boolean) {
        // Sends back everything the robot reported, so the switch alone cannot change how long a run lasts.
        val reported = _dockSettings.value.dryerAnswer
        val body = dryerSettingBody(reported, enabled, if (reported == null) _dockSettings.value.dryTimeSeconds else null)
        session.setDryerSetting(body).requireOk("app_set_dryer_setting")
        _dockSettings.update { it.copy(mopDrying = enabled, dryerAnswer = body) }
    }

    suspend fun setDryTime(seconds: Int) {
        val body = dryerSettingBody(_dockSettings.value.dryerAnswer, _dockSettings.value.mopDrying ?: true, seconds)
        session.setDryerSetting(body).requireOk("app_set_dryer_setting")
        _dockSettings.update { it.copy(dryTimeSeconds = seconds, dryerAnswer = body) }
    }

    suspend fun setWashWaterTemperature(value: Int) {
        session.setWashWaterTemperature(value).requireOk("set_wash_water_temperature")
        _dockSettings.update { it.copy(washWaterTemperature = value) }
    }

    private val _valleySettings = MutableStateFlow<ValleySettings?>(null)
    val valleySettings: StateFlow<ValleySettings?> = _valleySettings

    suspend fun fetchValleySettings() {
        val answer = session.getValleyElectricityTimer().requireOk("get_valley_electricity_timer").result
        val obj = (answer as? JsonArray)?.firstOrNull() as? JsonObject ?: answer as? JsonObject ?: return
        fun int(key: String) = (obj[key] as? JsonPrimitive)?.intOrNull
        _valleySettings.value = ValleySettings(
            enabled = int("enabled") == 1,
            startHour = int("start_hour") ?: 22,
            startMinute = int("start_minute") ?: 0,
            endHour = int("end_hour") ?: 6,
            endMinute = int("end_minute") ?: 0,
        )
    }

    suspend fun setValley(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        session.setValleyElectricityTimer(startHour, startMinute, endHour, endMinute).requireOk("set_valley_electricity_timer")
        _valleySettings.value = ValleySettings(true, startHour, startMinute, endHour, endMinute)
    }

    suspend fun disableValley() {
        session.closeValleyElectricityTimer().requireOk("close_valley_electricity_timer")
        _valleySettings.update { it?.copy(enabled = false) }
    }

    suspend fun setWashMode(mode: Int) {
        session.setWashTowelMode(mode).requireOk("set_wash_towel_mode")
        _dockSettings.update { it.copy(washMode = mode) }
    }

    suspend fun setWashFrequency(mode: Int, intervalMinutes: Int?) {
        // Room/smart modes still carry an interval. Preserve the robot's current value.
        val current = parseSmartWashSettings(session.getSmartWashParams().requireOk("get_smart_wash_params").result)
            ?: throw IllegalStateException("The robot's mop washing frequency is unavailable")
        _dockSettings.update { it.copy(smartWash = current) }
        val updated = current.withFrequency(mode, intervalMinutes)
        session.setSmartWashParams(updated).requireOk("set_smart_wash_params")
        _dockSettings.update { it.copy(smartWash = updated) }
    }

    suspend fun setAutoEmptyMode(mode: Int) {
        session.setDustCollectionMode(mode).requireOk("set_dust_collection_mode")
        _dockSettings.update { it.copy(autoEmptyMode = mode) }
    }

    /** Pumps the robot's built-in water tank out through the dock. A refusal is raised, not ignored. */
    suspend fun emptyInbuiltWaterTank() {
        val fresh = session.getStatus() ?: throw IllegalStateException("The robot's current status is unavailable")
        _status.update { it.merge(fresh) }
        if (!fresh.isDockedAndIdle()) {
            throw IllegalStateException("Dock the robot and finish its current task before emptying its water tank")
        }
        session.emptyInbuiltWaterTank().requireOk(APP_EMPTY_INBUILT_WATER_TANK)
    }


    suspend fun fetchCleanSummary(): List<Long> {
        val result = session.getCleanSummary().result ?: return emptyList()
        return when (result) {
            is JsonArray -> {
                if (result.size < 3) return emptyList()
                _cleanSummary.value = CleanSummary(
                    totalTimeSec = (result[0] as? JsonPrimitive)?.longOrNull ?: 0L,
                    totalAreaMm2 = (result[1] as? JsonPrimitive)?.longOrNull ?: 0L,
                    totalCount = (result[2] as? JsonPrimitive)?.intOrNull ?: 0,
                )
                (result.getOrNull(3) as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }
                    ?: emptyList()
            }
            is JsonObject -> {
                _cleanSummary.value = CleanSummary(
                    totalTimeSec = result["clean_time"]?.jsonPrimitive?.longOrNull ?: 0L,
                    totalAreaMm2 = result["clean_area"]?.jsonPrimitive?.longOrNull ?: 0L,
                    totalCount = result["clean_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    patrolCount = result["patrol_count"]?.jsonPrimitive?.intOrNull ?: 0,
                )
                (result["records"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }
                    ?: emptyList()
            }
            else -> emptyList()
        }
    }


    suspend fun fetchDndSettings() {
        val resp = session.getDndTimer()
        val obj = resp.result?.let { r ->
            when (r) {
                is JsonArray -> r.firstOrNull()?.jsonObject
                is JsonObject -> r
                else -> null
            }
        } ?: return
        _dndSettings.value = DndSettings(
            enabled = obj["enabled"]?.jsonPrimitive?.intOrNull == 1,
            startHour = obj["start_hour"]?.jsonPrimitive?.intOrNull ?: 22,
            startMinute = obj["start_minute"]?.jsonPrimitive?.intOrNull ?: 0,
            endHour = obj["end_hour"]?.jsonPrimitive?.intOrNull ?: 8,
            endMinute = obj["end_minute"]?.jsonPrimitive?.intOrNull ?: 0,
        )
    }

    suspend fun setDnd(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        session.setDndTimer(startHour, startMinute, endHour, endMinute).requireOk("set_dnd_timer")
        _dndSettings.update {
            it?.copy(enabled = true, startHour = startHour, startMinute = startMinute, endHour = endHour, endMinute = endMinute)
                ?: DndSettings(true, startHour, startMinute, endHour, endMinute)
        }
    }

    suspend fun disableDnd() {
        session.closeDndTimer().requireOk("close_dnd_timer")
        _dndSettings.update { it?.copy(enabled = false) }
    }


    /** Loads the robot's saved-map list into [floorMaps]. */
    suspend fun fetchFloorMaps() {
        val resp = session.getMultiMapsList()
        val obj = resp.result?.let { r ->
            when (r) {
                is JsonArray -> r.firstOrNull()?.jsonObject
                is JsonObject -> r
                else -> null
            }
        } ?: return
        val mapInfoArr = obj["map_info"]?.jsonArray ?: return
        _maxFloorMaps.value = obj["max_multi_map"]?.jsonPrimitive?.intOrNull
        _floorMaps.value = parseFloorMapList(mapInfoArr)
        _floorMapsLoaded.value = true
    }

    suspend fun switchFloor(mapFlag: Int) {
        mapManageBlockedReason()?.let { throw MapEditException(it) }
        session.loadMultiMap(mapFlag)
        _currentFloorFlag.value = mapFlag
        runCatching { refreshStatus() }
        rawSegmentTable = null
        _parsedMap.value = null
        _mapBytes.value = null
        runCatching { fetchMap() }
        // A Saros 20 took up to a minute to load the other map and kept sending the old one until
        // then, which showed under the new map's name (#54). Ask again often until it has caught up.
        floorSwitchRefreshJob?.cancel()
        // shortcut: map editing waits out the whole refresh window (about 1.5 min), since the old and
        // new map can't be told apart; end it early once the map says which floor it is.
        _floorSwitchLoading.value = true
        val generation = ++floorSwitchGeneration
        floorSwitchRefreshJob = scope.launch {
            try {
                repeat(FLOOR_SWITCH_MAP_REFRESHES) {
                    delay(MAP_FAST_POLL_MS)
                    runCatching { fetchMap() }
                }
            } finally {
                // A newer switch owns the flag; a cancelled older job must not clear it.
                if (generation == floorSwitchGeneration) _floorSwitchLoading.value = false
            }
        }
    }


    /** Seeds fabricated state for offline demo mode; no MQTT session is started. */
    private fun seedDemo() {
        _status.value = com.kodraliu.localrock.shared.demo.DemoData.status
        _consumableStatus.value = com.kodraliu.localrock.shared.demo.DemoData.consumable
        _cleanSummary.value = com.kodraliu.localrock.shared.demo.DemoData.cleanSummary
        _mapStatus.value = "Demo mode — live map unavailable"
    }

    private val mapFetchMutex = Mutex()

    /**
     * Serialised because the poll loop and the user's refresh button both call this, and
     * [VacuumSession] tracks a single outstanding map request — two at once orphaned the first.
     */
    suspend fun fetchMap(timeoutMs: Long = MAP_FETCH_TIMEOUT_MS): MapResponse =
        mapFetchMutex.withLock { fetchMapLocked(timeoutMs) }

    /**
     * Explicit user refresh: cancels any in-flight background poll fetch so a stale poll on a
     * half-open socket cannot block the refresh button behind [mapFetchMutex] for a full timeout.
     */
    suspend fun refreshMapNow(timeoutMs: Long = MANUAL_MAP_TIMEOUT_MS): MapResponse {
        mapPollWake.tryReceive()
        activeMapPollFetch?.let { pollFetch ->
            pollFetch.cancel()
            pollFetch.join()
        }
        return fetchMap(timeoutMs)
    }

    /**
     * A saved map, or with [backup] its on-robot backup, for showing in the map list. It takes its
     * turn with the live map, since the session tracks one map request at a time.
     */
    suspend fun fetchSavedMap(mapFlag: Int, backup: Boolean): ParsedMap = mapFetchMutex.withLock {
        readMap(session.fetchSavedMap(createSecurityData(rriotKeyProvider()), mapFlag, backup).data)
    }

    /** The map the robot drew for the run that began at [beginEpoch], for the history page. */
    suspend fun fetchCleanRecordMap(beginEpoch: Long): ParsedMap = mapFetchMutex.withLock {
        readMap(session.fetchCleanRecordMap(createSecurityData(rriotKeyProvider()), beginEpoch).data)
    }

    private fun isCarpetCustomCleanSupported(): Boolean = newFeatureBit(_robotFeatureSet.value, 49)

    private fun readMap(data: ByteArray): ParsedMap =
        runCatching { parseB01Map(data) }.getOrNull()
            ?: runCatching { parseLegacyMap(data, carpetCustomCleanSupported = isCarpetCustomCleanSupported()) }.getOrNull()
            ?: throw MapEditException("The robot sent a map this app can't read")

    private val photoMutex = Mutex()
    private val obstaclePhotos = mutableMapOf<String, ObstaclePhotoData>()

    /** The photo the robot keeps for an obstacle on the map (#36), fetched once per photo id. */
    suspend fun fetchObstaclePhoto(photoId: String): ObstaclePhotoData = photoMutex.withLock {
        obstaclePhotos[photoId]
            ?: session.fetchPhoto(createSecurityData(rriotKeyProvider()), photoId).also { obstaclePhotos[photoId] = it }
    }

    private val patrolThumbnails = mutableMapOf<Triple<Long, Int, Int>, List<PatrolThumbnail>>()
    private val patrolOriginals = mutableMapOf<String, ByteArray>()

    /** The thumbnails the robot took at one cruise point of a run, fetched once per point. */
    suspend fun fetchPatrolThumbnails(taskId: Long, x: Int, y: Int): List<PatrolThumbnail> = photoMutex.withLock {
        patrolThumbnails.getOrPut(Triple(taskId, x, y)) {
            parsePatrolThumbnails(session.fetchPatrolPhotoData(createSecurityData(rriotKeyProvider()), taskId, x, y))
        }
    }

    /** Full-resolution original for a single cruise/pet patrol photo id (`type = 0`). */
    suspend fun fetchPatrolOriginal(taskId: Long, x: Int, y: Int, photoId: String): ByteArray = photoMutex.withLock {
        patrolOriginals.getOrPut("$taskId:$photoId") {
            val raw = session.fetchPatrolPhotoData(
                security = createSecurityData(rriotKeyProvider()),
                taskId = taskId,
                x = x,
                y = y,
                photoId = photoId,
                type = PATROL_TYPE_ORIGINAL,
            )
            val isDirectImage = (raw.size >= 3 && raw[0] == 0xFF.toByte() && raw[1] == 0xD8.toByte()) ||
                (raw.size >= 4 && raw[0] == 0x89.toByte() && raw[1] == 0x50.toByte() && raw[2] == 0x4E.toByte() && raw[3] == 0x47.toByte())
            if (isDirectImage) raw else runCatching { parsePatrolThumbnails(raw).first().image }.getOrElse { raw }
        }
    }

    private suspend fun fetchMapLocked(timeoutMs: Long = MAP_FETCH_TIMEOUT_MS): MapResponse {
        if (demo) {
            _mapStatus.value = "Demo mode — live map unavailable"
            return MapResponse(requestId = 0, data = ByteArray(0))
        }
        _mapStatus.value = "requesting…"
        val sd = createSecurityData(rriotKeyProvider())
        try {
            runCatching { session.ensureSubscribed() }
            val resp = session.fetchMap(sd, timeoutMs = timeoutMs)
            _mapBytes.value = resp.data
            val sizeKb = resp.data.size / 1024
            // Try B01 first (Q-series / newer firmware), then legacy "rr"-magic (S-series).
            val b01 = runCatching { parseB01Map(resp.data) }
            val parsed = b01.getOrNull()
                ?: runCatching { parseLegacyMap(resp.data, carpetCustomCleanSupported = isCarpetCustomCleanSupported()) }.getOrNull()
            _parsedMap.value = parsed
            if (parsed != null && parsed.rooms.isNotEmpty()) {
                _rooms.value = parsed.rooms
            }
            applyRoomNames()
            if (parsed == null) {
                val first8 = resp.data.take(8).joinToString("") {
                    val v = it.toInt() and 0xff
                    "${HEX[v ushr 4]}${HEX[v and 0x0f]}"
                }
                val savedPath = saveDebugBlob("vaclocal-map-${duid}-${nowEpochSeconds()}.bin", resp.data)
                val saved = savedPath?.let { " • saved → $it" } ?: ""
                _mapStatus.value = "ok: $sizeKb KB, no parser matched — head=$first8$saved"
            } else {
                val format = if (b01.isSuccess) "B01" else "legacy"
                _mapStatus.value = "ok: $sizeKb KB, ${parsed.width}×${parsed.height} $format"
            }
            return resp
        } catch (e: Throwable) {
            if (e is TimeoutCancellationException || e !is CancellationException) {
                _mapStatus.value = "failed: ${e::class.simpleName}: ${e.message ?: "(no message)"}"
            }
            throw e
        }
    }

    internal companion object {
        val HEX = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f')
        val ConsumableJson = Json { ignoreUnknownKeys = true; explicitNulls = false }
        const val MAP_FAST_POLL_MS = 8_000L
        const val MAP_IDLE_POLL_MS = 60_000L
        const val MAP_RETRY_MS = 5_000L
        const val MAP_FETCH_TIMEOUT_MS = 60_000L
        const val MANUAL_MAP_TIMEOUT_MS = 15_000L
        const val RECONNECT_DROP_WAIT_MS = 500L
        /** Map requests after a floor switch, [MAP_FAST_POLL_MS] apart: about a minute and a half. */
        const val FLOOR_SWITCH_MAP_REFRESHES = 12
        const val MAX_HISTORY_RECORDS = 20
        const val MAX_TIMELINE_PAGES = 20

        const val READBACK_ATTEMPTS = 4
        const val READBACK_DELAY_MS = 2_000L
        const val SPLIT_RETRY_DELAY_MS = 12_000L
        const val STATUS_READBACK_ATTEMPTS = 6
        const val STATUS_READBACK_DELAY_MS = 1_000L

        const val NOT_CONFIRMED =
            "The robot accepted the change, but the map does not show it yet. Refresh the map in a moment to check."

        const val ROOM_MODES_NOT_CONFIRMED =
            "The robot accepted the room settings, but does not report them back. Open the cleaning mode again to check."

        const val MAP_NOT_KEPT =
            "Map saving is now on, but the robot did not keep the map it had built. " +
                "Let it clean or map the home once more, then save the map."

        const val STALE_LINK_FAILURE_THRESHOLD = 3

        /** Silence that, together with failing polls, means the link really is gone. */
        const val STALE_LINK_SILENCE_MS = 30_000L
        val ACTIVE_STATES = setOf(
            VacuumStateCodes.STARTING,
            VacuumStateCodes.CLEANING,
            VacuumStateCodes.RETURNING_HOME,
            VacuumStateCodes.MANUAL_MODE,
            VacuumStateCodes.PAUSED,
            VacuumStateCodes.SPOT_CLEANING,
            VacuumStateCodes.DOCKING,
            VacuumStateCodes.GOING_TO_TARGET,
            VacuumStateCodes.ZONED_CLEANING,
            VacuumStateCodes.SEGMENT_CLEANING,
            VacuumStateCodes.MAPPING,
            VacuumStateCodes.PATROLLING,
        )
    }
}

internal fun buildCron(minute: Int, hour: Int, weekdays: Set<Int>, date: TimerDate? = null): String {
    if (date != null) return "$minute $hour ${date.day} ${date.month} *"
    // Every day lists all seven, as the official app's own cron does (captured live).
    val days = weekdays.ifEmpty { setOf(0, 1, 2, 3, 4, 5, 6) }.sorted().joinToString(",")
    return "$minute $hour * * $days"
}

internal fun parseCronTimer(
    id: String,
    enabled: Boolean,
    cron: String,
    settings: TimerSettings = TimerSettings(),
): CleanTimer? {
    val parts = cron.trim().split(Regex("\\s+"))
    if (parts.size < 5) return null
    val minute = parts[0].toIntOrNull() ?: return null
    val hour = parts[1].toIntOrNull() ?: return null
    // "*" or "?" (the server's own wording) means no weekday is pinned.
    val weekdays = if (parts[4] == "*" || parts[4] == "?") emptySet()
    else parts[4].split(",").mapNotNull { it.toIntOrNull() }.toSet()
    // A day of the month and a month both pinned is a one-time schedule, not an every-day one.
    val day = parts[2].toIntOrNull()
    val month = parts[3].toIntOrNull()
    val date = if (day != null && month != null) TimerDate(month, day) else null
    return CleanTimer(
        id = id, enabled = enabled, hour = hour, minute = minute, weekdays = weekdays, settings = settings,
        date = date,
    )
}

/**
 * The schedules in a get_timer answer, `[[id, "on"|"off", [cron, ["start_clean", {options}]]], ...]`.
 * Entries that don't have that shape are skipped; the options object is optional.
 */
internal fun parseTimerList(result: JsonElement?): List<CleanTimer> {
    val list = result as? JsonArray ?: return emptyList()
    return list.mapNotNull { entry ->
        if (entry !is JsonArray || entry.size < 3) return@mapNotNull null
        val id = entry[0].jsonPrimitive.contentOrNull ?: return@mapNotNull null
        val enabled = entry[1].jsonPrimitive.contentOrNull == "on"
        val details = runCatching { entry[2].jsonArray }.getOrNull() ?: return@mapNotNull null
        val cron = details.firstOrNull()?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        val action = runCatching { details[1].jsonArray }.getOrNull()
        parseCronTimer(id, enabled, cron, parseTimerSettings(action?.getOrNull(1)))
    }
}

const val CONSUMABLE_UNSUPPORTED = "unsupported"

/** A room with its home name, its type tag and whether the robot's room table lists it. */
internal fun ParsedMapRoom.withRoomTable(
    segmentToRoomId: Map<Int, Long>,
    homeRoomNames: Map<Long, String>,
    table: List<SegmentEntry>?,
): ParsedMapRoom {
    val tagId = table?.firstOrNull { it.segment == id }?.tagId
    return copy(
        name = segmentToRoomId[id]?.let { homeRoomNames[it] } ?: name,
        tag = tagId,
        // The segment mapping outlives the raw table, which is cleared on a floor switch or map save.
        inRoomTable = id in segmentToRoomId || table?.any { it.segment == id } == true,
    )
}

/**
 * Segment id -> Roborock room id from a `get_room_mapping` result (`[[segment, "roomId", tag], ...]`).
 * Only the first two columns are read, which every firmware returns.
 */
internal fun parseRoomMapping(result: JsonElement?): Map<Int, Long> {
    if (result !is JsonArray) return emptyMap()
    return result.mapNotNull { entry ->
        if (entry is JsonArray && entry.size >= 2) {
            val segment = entry[0].jsonPrimitive.intOrNull ?: return@mapNotNull null
            val roomId = entry[1].jsonPrimitive.content.toLongOrNull() ?: return@mapNotNull null
            segment to roomId
        } else null
    }.toMap()
}


internal fun mapPollIntervalMs(live: Boolean, normalMs: Long): Long = if (live) 1_200L else normalMs

/**
 * Normal (non-live-view) interval before the next map poll. Any failed fetch retries quickly even
 * after an earlier map succeeded, so a background disconnect never stalls map updates for a minute.
 */
internal fun mapPollNormalIntervalMs(loaded: Boolean, lastFailed: Boolean, active: Boolean): Long = when {
    !loaded || lastFailed -> VacuumRepository.MAP_RETRY_MS
    active -> VacuumRepository.MAP_FAST_POLL_MS
    else -> VacuumRepository.MAP_IDLE_POLL_MS
}

internal fun VacuumStatus.merge(fresh: VacuumStatus): VacuumStatus = fresh.copy(
    battery = fresh.battery ?: battery,
    state = fresh.state ?: state,
    fanPower = fresh.fanPower ?: fanPower,
    cleanSequenceType = fresh.cleanSequenceType ?: cleanSequenceType,
    cleanArea = fresh.cleanArea ?: cleanArea,
    cleanTime = fresh.cleanTime ?: cleanTime,
    errorCode = fresh.errorCode ?: errorCode,
    waterBoxStatus = fresh.waterBoxStatus ?: waterBoxStatus,
    waterBoxCustomMode = fresh.waterBoxCustomMode ?: waterBoxCustomMode,
    chargeStatus = fresh.chargeStatus ?: chargeStatus,
    dockErrorStatus = fresh.dockErrorStatus ?: dockErrorStatus,
    dockType = fresh.dockType ?: dockType,
    dockStatus = fresh.dockStatus ?: dockStatus,
    dryStatus = fresh.dryStatus ?: dryStatus,
    remainingDryTimeSec = fresh.remainingDryTimeSec ?: remainingDryTimeSec,
    mapStatus = fresh.mapStatus ?: mapStatus,
    labStatus = fresh.labStatus ?: labStatus,
    switchMapMode = fresh.switchMapMode ?: switchMapMode,
    inCleaning = fresh.inCleaning ?: inCleaning,
    cleanPercent = fresh.cleanPercent ?: cleanPercent,
)


internal fun VacuumStatus.applyDpsPush(push: Map<Int, JsonElement>): VacuumStatus {
    if (push.isEmpty()) return this
    val state = push[121]?.jsonPrimitive?.intOrNull ?: state
    val battery = push[122]?.jsonPrimitive?.intOrNull ?: battery
    val fanPower = push[123]?.jsonPrimitive?.intOrNull ?: fanPower
    val waterBoxMode = push[124]?.jsonPrimitive?.intOrNull ?: waterBoxCustomMode
    val errorCode = push[120]?.jsonPrimitive?.intOrNull ?: this.errorCode
    val chargeStatus = push[133]?.jsonPrimitive?.intOrNull ?: this.chargeStatus
    val dryStatus = push[134]?.jsonPrimitive?.intOrNull ?: this.dryStatus
    return copy(
        state = state,
        battery = battery,
        fanPower = fanPower,
        waterBoxCustomMode = waterBoxMode,
        errorCode = errorCode,
        chargeStatus = chargeStatus,
        dryStatus = dryStatus,
    )
}

/**
 * A number out of a command answer, whatever shape the firmware used: `45`, `[45]`, `{"key": 45}`
 * or `[{"key": 45}]`. [key] names the field when the answer is an object. Any other shape is null.
 */
internal fun JsonElement?.asAnswerInt(key: String? = null): Int? = when (this) {
    is JsonPrimitive -> intOrNull
    is JsonArray -> firstOrNull().asAnswerInt(key)
    is JsonObject -> if (key == null) null else get(key).asAnswerInt()
    else -> null
}
