package com.kodraliu.localrock.shared.quick

import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.model.Scene
import com.kodraliu.localrock.shared.model.SceneRunResult
import com.kodraliu.localrock.shared.mqtt.MqttClientException
import com.kodraliu.localrock.shared.vacuum.RobotCommandException
import com.kodraliu.localrock.shared.vacuum.RobotSilentException
import com.kodraliu.localrock.shared.vacuum.VacuumStatus
import com.kodraliu.localrock.shared.vacuum.cleanSequenceFor
import com.kodraliu.localrock.ui.vacuum.routineRunMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What the app offers a quick action. [com.kodraliu.localrock.shared.AppContainer] is the real one. */
internal interface QuickActionHost {
    val isSignedIn: Boolean
    val isDemo: Boolean
    val lastOpenedDuid: String?

    /** The robots in the home; [refresh] asks the server again instead of using what is loaded. */
    suspend fun devices(refresh: Boolean): List<Device>

    /** Connects to the server if needed and opens a session on [device]; throws when the server can't be reached. */
    suspend fun connect(device: Device): RobotLink

    /** Room id -> name for the home, as the server names them. */
    suspend fun roomNames(): Map<Long, String>

    /** The full-clean order saved in the app for this robot and map; empty when none is set. */
    fun savedCleanOrder(duid: String, mapFlag: Int): List<Int>
    suspend fun routines(duid: String): List<Scene>
    suspend fun runRoutine(sceneId: Long): SceneRunResult
}

/** What came of a quick action, worded for a Siri reply or a toast. */
sealed interface QuickActionResult {
    val message: String

    data class Done(override val message: String) : QuickActionResult

    /** Nothing had to be sent: the robot was already doing what was asked. */
    data class AlreadyDone(override val message: String) : QuickActionResult

    data class Failed(val reason: Reason, override val message: String) : QuickActionResult

    val succeeded: Boolean get() = this !is Failed

    enum class Reason {
        NOT_SIGNED_IN, DEMO, NO_ROBOTS, ROBOT_NOT_FOUND, CHOOSE_ROBOT, BUSY, UNKNOWN_ROOMS,
        UNKNOWN_ROUTINE, UNREACHABLE, ROBOT_SILENT, ROBOT_REFUSED, TIMED_OUT, FAILED,
    }
}

data class QuickRobot(val duid: String, val name: String)
data class QuickRoom(val duid: String, val segmentId: Int, val name: String)
data class QuickRoutine(val duid: String, val sceneId: Long, val name: String)

/**
 * Runs [QuickActionRequest]s without the robot's screen, and lists what the system pickers offer
 * (robots, rooms, routines). Each robot command goes over a session of its own, closed again before
 * returning.
 */
class QuickActions internal constructor(
    private val host: QuickActionHost,
    /** Siri gives an intent about 30 s; leave room for the reply. */
    private val timeoutMs: Long = 25_000L,
) {
    /**
     * Sessions on one robot must not share request ids, and every quick-action session uses the
     * same range: one at a time.
     */
    private val sessionLock = Mutex()

    /** Never throws, short of cancellation: every failure comes back as [QuickActionResult.Failed]. */
    suspend fun run(request: QuickActionRequest): QuickActionResult =
        withTimeoutOrNull(timeoutMs) { runChecked(request) }
            ?: QuickActionResult.Failed(QuickActionResult.Reason.TIMED_OUT, "The robot took too long to answer.")

    @Throws(Exception::class)
    suspend fun robots(): List<QuickRobot> {
        if (!host.isSignedIn || host.isDemo) return emptyList()
        val robots = paired(host.devices(refresh = false)).ifEmpty { paired(host.devices(refresh = true)) }
        return robots.map { QuickRobot(it.duid, it.name) }
    }

    /** The rooms on [duid]'s current map, named as in the app; throws when the robot can't be asked. */
    @Throws(Exception::class)
    suspend fun rooms(duid: String?): List<QuickRoom> {
        val device = (resolve(duid) as? RobotPick.Found)?.device ?: return emptyList()
        val segments = withLink(device) { it.roomMapping() } ?: return emptyList()
        val names = runCatching { host.roomNames() }.getOrDefault(emptyMap())
        return segments.entries
            .sortedBy { it.key }
            .map { (segment, roomId) -> QuickRoom(device.duid, segment, names[roomId] ?: "Room $segment") }
    }

    @Throws(Exception::class)
    suspend fun routines(duid: String?): List<QuickRoutine> {
        val device = (resolve(duid) as? RobotPick.Found)?.device ?: return emptyList()
        return host.routines(device.duid)
            .filter { it.enabled }
            .map { QuickRoutine(device.duid, it.id, it.name) }
    }

    private suspend fun runChecked(request: QuickActionRequest): QuickActionResult {
        if (!host.isSignedIn) return failed(QuickActionResult.Reason.NOT_SIGNED_IN, "Open LocalRock and sign in first.")
        if (host.isDemo) return failed(QuickActionResult.Reason.DEMO, "LocalRock is in demo mode. Sign in to your server to control a robot.")
        var name = "The robot"
        return try {
            val device = when (val pick = resolve(request.duid)) {
                is RobotPick.Found -> pick.device
                RobotPick.NoRobots -> return failed(QuickActionResult.Reason.NO_ROBOTS, "There is no robot in LocalRock yet.")
                RobotPick.NotFound -> return failed(QuickActionResult.Reason.ROBOT_NOT_FOUND, "That robot is no longer in LocalRock.")
                is RobotPick.Ambiguous -> return failed(
                    QuickActionResult.Reason.CHOOSE_ROBOT,
                    "Which robot? Choose one of ${pick.names.joinToString(", ")}, or open it once in LocalRock.",
                )
            }
            name = device.name
            when (val action = request.action) {
                is QuickAction.RunRoutine -> runRoutine(device, action.sceneId)
                else -> withLink(device) { command(device, it, action) }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            failed(QuickActionResult.Reason.ROBOT_SILENT, "$name didn't answer. Is it switched on and on Wi-Fi?")
        } catch (e: CancellationException) {
            throw e
        } catch (e: RobotSilentException) {
            failed(QuickActionResult.Reason.ROBOT_SILENT, "$name didn't answer. Is it switched on and on Wi-Fi?")
        } catch (e: MqttClientException) {
            failed(QuickActionResult.Reason.UNREACHABLE, "Can't reach your LocalRock server. Are you on your home network?")
        } catch (e: RobotCommandException) {
            failed(QuickActionResult.Reason.ROBOT_REFUSED, e.message ?: "$name refused the command.")
        } catch (e: Throwable) {
            failed(QuickActionResult.Reason.FAILED, e.message ?: "Something went wrong.")
        }
    }

    private suspend fun command(device: Device, link: RobotLink, action: QuickAction): QuickActionResult {
        val name = device.name
        val status = link.status()
        return when (action) {
            QuickAction.Start -> when (val plan = startPlan(status)) {
                StartPlan.AlreadyCleaning -> QuickActionResult.AlreadyDone("$name is already cleaning.")
                is StartPlan.Resume -> {
                    when (plan.inCleaning) {
                        1 -> link.start()
                        2 -> link.resumeZoned()
                        3 -> link.resumeSegments()
                        else -> return failed(QuickActionResult.Reason.FAILED, "There is no supported cleaning task to resume")
                    }
                    QuickActionResult.Done("$name is cleaning again.")
                }
                is StartPlan.FullClean -> {
                    plan.mapFlag?.let { flag -> applySavedOrder(link, host.savedCleanOrder(device.duid, flag)) }
                    link.start()
                    QuickActionResult.Done("$name started cleaning.")
                }
            }
            QuickAction.Pause ->
                if (shouldPause(status)) {
                    link.pause()
                    QuickActionResult.Done("$name paused.")
                } else {
                    QuickActionResult.AlreadyDone("$name isn't cleaning.")
                }
            QuickAction.Dock -> when (dockPlan(status)) {
                DockPlan.ALREADY_DOCKED -> QuickActionResult.AlreadyDone("$name is already on its dock.")
                DockPlan.ALREADY_GOING -> QuickActionResult.AlreadyDone("$name is already on its way to the dock.")
                DockPlan.SEND -> {
                    link.dock()
                    QuickActionResult.Done("$name is going back to its dock.")
                }
            }
            // Shortcuts lets a room be picked twice; it is cleaned once, in its first place.
            is QuickAction.CleanRooms -> cleanRooms(name, link, status, action.segmentIds.distinct())
            is QuickAction.RunRoutine -> error("Routines do not use a robot link")
        }
    }

    private suspend fun cleanRooms(name: String, link: RobotLink, status: VacuumStatus?, segments: List<Int>): QuickActionResult {
        if (busyForRooms(status)) {
            return failed(QuickActionResult.Reason.BUSY, "$name is busy. Pause it or send it home first.")
        }
        val onMap = runCatching { link.roomMapping() }.getOrNull()?.keys
        val missing = unknownSegments(segments, onMap)
        if (missing.isNotEmpty()) {
            return failed(
                QuickActionResult.Reason.UNKNOWN_ROOMS,
                "$name's current map doesn't have ${if (missing.size == 1) "that room" else "those rooms"}. Pick the rooms again.",
            )
        }
        if (segments.size >= 2) bestEffort { cleanSequenceFor(segments, link.cleanSequence())?.let { link.setCleanSequence(it) } }
        link.cleanSegments(segments, repeat = 1)
        return QuickActionResult.Done(
            if (segments.size == 1) "$name is cleaning the room." else "$name is cleaning ${segments.size} rooms.",
        )
    }

    /** VacuumRepository.clean: put the robot's sequence back to the saved full-clean order first. */
    private suspend fun applySavedOrder(link: RobotLink, saved: List<Int>) {
        if (saved.isEmpty()) return
        bestEffort {
            val onMap = link.roomMapping()?.keys
            val order = fullCleanOrder(saved, onMap)
            if (order.isNotEmpty() && order != link.cleanSequence()) link.setCleanSequence(order)
        }
    }

    private suspend fun runRoutine(device: Device, sceneId: Long): QuickActionResult {
        val known = runCatching { host.routines(device.duid) }.getOrNull()
        val scene = known?.find { it.id == sceneId }
        if (known != null && scene == null) {
            return failed(QuickActionResult.Reason.UNKNOWN_ROUTINE, "That routine no longer exists on your server.")
        }
        val result = host.runRoutine(sceneId)
        return QuickActionResult.Done(routineRunMessage(scene?.name ?: "The routine", result))
    }

    private suspend fun resolve(duid: String?): RobotPick {
        if (!host.isSignedIn || host.isDemo) return RobotPick.NoRobots
        val first = pickRobot(host.devices(refresh = false), duid, host.lastOpenedDuid)
        if (first is RobotPick.Found || first is RobotPick.Ambiguous) return first
        // A robot added since the list was loaded, or a cold start with nothing loaded yet.
        return pickRobot(host.devices(refresh = true), duid, host.lastOpenedDuid)
    }

    private suspend fun <T> withLink(device: Device, block: suspend (RobotLink) -> T): T = sessionLock.withLock {
        val link = host.connect(device)
        try {
            block(link)
        } finally {
            withContext(NonCancellable) { runCatching { link.close() } }
        }
    }

    private fun paired(devices: List<Device>) = devices.filter { it.localKey != null }

    private fun failed(reason: QuickActionResult.Reason, message: String) = QuickActionResult.Failed(reason, message)
}

/** Best effort, as VacuumRepository.writeCleanSequence: a robot that refuses still cleans, in its own order. */
private suspend fun bestEffort(block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        if (e !is TimeoutCancellationException) throw e
        currentCoroutineContext().ensureActive()
    } catch (e: Throwable) {
        println("[VacLocal] quick action: room order not stored: $e")
    }
}
