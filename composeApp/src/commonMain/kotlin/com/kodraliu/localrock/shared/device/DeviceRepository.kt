package com.kodraliu.localrock.shared.device

import com.kodraliu.localrock.shared.auth.AuthRepository
import com.kodraliu.localrock.shared.demo.DemoData
import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.model.FirmwareStartResult
import com.kodraliu.localrock.shared.model.FirmwareUpdateInfo
import com.kodraliu.localrock.shared.model.Home
import com.kodraliu.localrock.shared.model.LastKnown
import com.kodraliu.localrock.shared.model.Product
import com.kodraliu.localrock.shared.model.Room
import com.kodraliu.localrock.shared.model.Scene
import com.kodraliu.localrock.shared.model.SceneRunResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

class DeviceRepository(
    private val deviceApi: DeviceApi,
    private val authRepository: AuthRepository,
    private val isDemo: () -> Boolean = { false },
    /** Asks one robot whether it is there: true on a reply, false on silence, throws if it could not ask. */
    private val probe: suspend (Device) -> Boolean = { it.online },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _home = MutableStateFlow<Home?>(null)
    val home: StateFlow<Home?> = _home.asStateFlow()

    val devices: StateFlow<List<Device>> get() = _devicesFlow

    private val _devicesFlow = MutableStateFlow<List<Device>>(emptyList())

    private val _products = MutableStateFlow<Map<String, Product>>(emptyMap())
    val productsByDuid: StateFlow<Map<String, Product>> = _products.asStateFlow()

    /** Per duid; a robot with no entry has not been asked, so its server `online` flag is all there is. */
    private val _reachability = MutableStateFlow<Map<String, Reachability>>(emptyMap())
    val reachability: StateFlow<Map<String, Reachability>> = _reachability.asStateFlow()

    /** Robots the server knows from the cloud import but has never paired; they open Add vacuum when tapped. */
    private val neverHeard = NeverHeard(scope) { duid -> deviceApi.lastKnown(duid, false).known }

    /** Never heard from, and (for a robot we can probe) the probe has said offline; see [unpairedDuids]. */
    val unpaired: StateFlow<Set<String>> = combine(neverHeard.duids, _reachability, _devicesFlow) { never, reach, devices ->
        unpairedDuids(never, reach, devices)
    }.stateIn(scope, SharingStarted.Eagerly, emptySet())

    private var probeJob: Job? = null

    /**
     * Ask every paired robot directly whether it is reachable. Returns at once; verdicts land in
     * [reachability] as they come in. A robot keeps its previous verdict while it is re-checked,
     * so a refresh does not flicker every card through "Checking".
     */
    fun probeReachability() {
        if (isDemo()) return
        val targets = _devicesFlow.value.filter { it.localKey != null }
        probeJob?.cancel()
        _reachability.update { previous ->
            targets.associate { device ->
                val known = previous[device.duid]?.takeIf { it != Reachability.CHECKING }
                device.duid to (known ?: Reachability.CHECKING)
            }
        }
        probeJob = scope.launch {
            for (device in targets) launch {
                val verdict = try {
                    if (probe(device)) Reachability.ONLINE else Reachability.OFFLINE
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // Could not ask at all (no MQTT link), which says nothing about the robot.
                    println("[VacLocal] reachability probe for ${device.duid} could not run: ${e.message}")
                    null
                }
                _reachability.update { current ->
                    if (_devicesFlow.value.none { it.duid == device.duid }) current - device.duid
                    else if (verdict == null) current - device.duid
                    else current + (device.duid to verdict)
                }
            }
        }
    }

    suspend fun refresh() {
        if (isDemo()) {
            val home = DemoData.home
            _home.value = home
            _devicesFlow.value = home.devices.sortedForList()
            val productsByDeviceId = home.products.associateBy { it.id }
            _products.value = home.devices.associate { it.duid to productsByDeviceId[it.productId]!! }
            return
        }
        val token = authRepository.token() ?: error("Not logged in")
        // NOTE: do NOT call /nc/prepare here. It's an onboarding-only ("network config prepare")
        // endpoint; calling it on every refresh made local_roborock_server fabricate a phantom
        // "rr_<id>" runtime-credential device (local_key_source=onboarding_nc) that then showed up
        // as a ghost vacuum in the device list. The result was discarded anyway.
        val detail = deviceApi.getHomeDetail(token)
        val homeId = detail.resolvedHomeId ?: error("Server did not return a home id")
        val home = deviceApi.getHome(homeId)
        _home.value = home
        _devicesFlow.value = home.devices.sortedForList()
        val productsByDeviceId = home.products.associateBy { it.id }
        _products.value = home.devices.mapNotNull { d -> productsByDeviceId[d.productId]?.let { d.duid to it } }.toMap()
        neverHeard.refresh(home.devices)
    }

    /** Unregisters [duid] from the server (or removes it locally in demo mode) and prunes cached state. */
    suspend fun removeDevice(duid: String) {
        if (!isDemo()) {
            deviceApi.deleteDevice(duid)
        }
        _devicesFlow.update { list -> list.filterNot { it.duid == duid } }
        _products.update { it - duid }
        _reachability.update { it - duid }
        _home.update { current -> current?.copy(devices = current.devices.filterNot { it.duid == duid }) }
    }

    /** Create (or look up by name) a cloud room in the current home. */
    suspend fun createRoom(name: String): Room {
        if (isDemo()) error("Rooms can't be renamed in demo mode")
        val homeId = _home.value?.id ?: error("Home not loaded")
        return deviceApi.createRoom(homeId, name)
    }

    suspend fun voicePackages(model: String): JsonElement {
        if (isDemo()) error("Voice packs are not available in demo mode")
        return deviceApi.voicePackages(model)
    }

    /** Routines saved for [duid] (made in the official app; local_roborock_server keeps them). */
    suspend fun scenes(duid: String): List<Scene> {
        if (isDemo()) return emptyList()
        return deviceApi.getScenes(duid)
    }

    suspend fun runScene(sceneId: Long): SceneRunResult {
        if (isDemo()) error("Routines can't be run in demo mode")
        return deviceApi.executeScene(sceneId)
    }

    /** What the server last heard from [duid], or null in demo mode or when it has heard nothing. */
    suspend fun lastKnown(duid: String, includeMap: Boolean = true): LastKnown? {
        if (isDemo()) return null
        return deviceApi.lastKnown(duid, includeMap).takeIf { it.known }
    }

    suspend fun startFirmwareUpdate(duid: String): FirmwareStartResult {
        if (isDemo()) return FirmwareStartResult(false, null, "Updates are not available in demo mode")
        return deviceApi.startFirmwareUpdate(duid)
    }

    suspend fun checkFirmwareUpdate(duid: String): FirmwareUpdateInfo? {
        if (isDemo()) {
            val fv = _devicesFlow.value.find { it.duid == duid }?.fv
            return FirmwareUpdateInfo(currentVersion = fv, version = fv, updatable = false)
        }
        return deviceApi.checkFirmwareUpdate(duid)
    }
}
