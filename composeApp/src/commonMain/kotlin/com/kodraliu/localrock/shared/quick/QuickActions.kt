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
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What the app offers a quick action. [com.kodraliu.localrock.shared.AppContainer] is the real one. */
internal interface QuickActionHost {
    val isSignedIn: Boolean
    val isDemo: Boolean
    val lastOpenedDuid: String?

    /** The robots in the home; [refresh] asks the server again instead of using what is loaded. */
    suspend fun devices(refresh: Boolean): List<Device>

    /** Connects to the server if needed and opens a session on [device]; throws when the server can't be reached. */
    suspend fun connect(device: Device): RobotLink

    /**
     * Replaces the link to the server, unless something came in on it after [since]. An open
     * session carries on over the new one. Throws when the server can't be reached.
     */
    suspend fun renewLink(since: TimeMark)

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

/** Why there is nothing to pick from, worded for the user. */
class QuickActionException(val failure: QuickActionResult.Failed) : Exception(failure.message)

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
    suspend fun robots(): List<QuickRobot> = listing {
        requireServer()
        val robots = paired(devices(refresh = false)).ifEmpty { paired(devices(refresh = true)) }
        robots.map { QuickRobot(it.duid, it.name) }
    }

    /** The rooms on [duid]'s current map, named as in the app. */
    @Throws(Exception::class)
    suspend fun rooms(duid: String?): List<QuickRoom> = listing {
        val device = robotFor(duid)
        val segments = withLink(device, { it.roomMapping() }) { _, mapping -> mapping } ?: return@listing emptyList()
        val names = runCatching { host.roomNames() }.getOrDefault(emptyMap())
        segments.entries
            .sortedBy { it.key }
            .map { (segment, roomId) -> QuickRoom(device.duid, segment, names[roomId] ?: "Room $segment") }
    }

    /** Empty, not an error, while there is no robot to list them for: the launcher then drops its routine shortcuts. */
    @Throws(Exception::class)
    suspend fun routines(duid: String?): List<QuickRoutine> = listing {
        val device = (resolve(duid) as? RobotPick.Found)?.device ?: return@listing emptyList()
        askServer { host.routines(device.duid) }
            .filter { it.enabled }
            .map { QuickRoutine(device.duid, it.id, it.name) }
    }

    private suspend fun runChecked(request: QuickActionRequest): QuickActionResult {
        var name = "The robot"
        return try {
            val device = robotFor(request.duid)
            name = device.name
            when (val action = request.action) {
                is QuickAction.RunRoutine -> runRoutine(device, action.sceneId)
                else -> withLink(device, { it.status() }) { link, status -> command(device, link, status, action) }
            }
        } catch (e: Throwable) {
            failure(e, name)
        }
    }

    private fun requireServer() {
        if (!host.isSignedIn) refuse(QuickActionResult.Reason.NOT_SIGNED_IN, "Open LocalRock and sign in first.")
        if (host.isDemo) refuse(QuickActionResult.Reason.DEMO, "LocalRock is in demo mode. Sign in to your server to control a robot.")
    }

    private suspend fun robotFor(duid: String?): Device {
        requireServer()
        return when (val pick = resolve(duid)) {
            is RobotPick.Found -> pick.device
            RobotPick.NoRobots -> refuse(QuickActionResult.Reason.NO_ROBOTS, "There is no robot in LocalRock yet.")
            RobotPick.NotFound -> refuse(QuickActionResult.Reason.ROBOT_NOT_FOUND, "That robot is no longer in LocalRock.")
            is RobotPick.Ambiguous -> refuse(
                QuickActionResult.Reason.CHOOSE_ROBOT,
                "Which robot? Choose one of ${pick.names.joinToString(", ")}, or open it once in LocalRock.",
            )
        }
    }

    /** Words [e] for the user, or throws when it is the action itself that was cancelled. */
    private suspend fun failure(e: Throwable, name: String): QuickActionResult.Failed {
        currentCoroutineContext().ensureActive()
        return when (e) {
            is QuickActionException -> e.failure
            is TimeoutCancellationException, is RobotSilentException ->
                failed(QuickActionResult.Reason.ROBOT_SILENT, "$name didn't answer. Is it switched on and on Wi-Fi?")
            is CancellationException -> throw e
            is MqttClientException, is IOException ->
                failed(QuickActionResult.Reason.UNREACHABLE, "Can't reach your LocalRock server. Are you on your home network?")
            is RobotCommandException -> failed(QuickActionResult.Reason.ROBOT_REFUSED, e.message ?: "$name refused the command.")
            else -> failed(QuickActionResult.Reason.FAILED, e.message ?: "Something went wrong.")
        }
    }

    private suspend fun <T> listing(load: suspend () -> List<T>): List<T> = try {
        withTimeout(timeoutMs) { load() }
    } catch (e: Throwable) {
        throw QuickActionException(failure(e, "The robot"))
    }

    private suspend fun command(device: Device, link: RobotLink, status: VacuumStatus?, action: QuickAction): QuickActionResult {
        val name = device.name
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
        // A server that can't list its routines may still run one; a server out of reach can't.
        val known = runCatching { askServer { host.routines(device.duid) } }
            .onFailure { if (it is IOException || it is CancellationException) throw it }
            .getOrNull()
        val scene = known?.find { it.id == sceneId }
        if (known != null && scene == null) {
            return failed(QuickActionResult.Reason.UNKNOWN_ROUTINE, "That routine no longer exists on your server.")
        }
        val result = host.runRoutine(sceneId)
        return QuickActionResult.Done(routineRunMessage(scene?.name ?: "The routine", result))
    }

    private suspend fun resolve(duid: String?): RobotPick {
        if (!host.isSignedIn || host.isDemo) return RobotPick.NoRobots
        val first = pickRobot(devices(refresh = false), duid, host.lastOpenedDuid)
        if (first is RobotPick.Found || first is RobotPick.Ambiguous) return first
        // A robot added since the list was loaded, or a cold start with nothing loaded yet.
        return pickRobot(devices(refresh = true), duid, host.lastOpenedDuid)
    }

    private suspend fun devices(refresh: Boolean): List<Device> = askServer { host.devices(refresh) }

    /** The phone itself waits a minute for a server it can't reach, longer than Siri does. */
    private suspend fun <T : Any> askServer(question: suspend () -> T): T =
        withTimeoutOrNull(SERVER_TIMEOUT_MS) { question() } ?: throw IOException("The server didn't answer")

    /**
     * Opens a session on [device], asks it [question] and passes the answer to [then].
     *
     * The app was probably asleep until now, and its link to the server can have died meanwhile
     * while it still looks open. So when the question gets no answer, the link is renewed and the
     * question asked once more. Commands are never sent twice.
     */
    private suspend fun <A, T> withLink(
        device: Device,
        question: suspend (RobotLink) -> A,
        then: suspend (RobotLink, A) -> T,
    ): T = sessionLock.withLock {
        val started = TimeSource.Monotonic.markNow()
        val link = host.connect(device)
        try {
            val answer = try {
                withTimeout(FIRST_ANSWER_MS) { question(link) }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (e !is TimeoutCancellationException && e !is MqttClientException) throw e
                host.renewLink(started)
                question(link)
            }
            then(link, answer)
        } finally {
            withContext(NonCancellable) { runCatching { link.close() } }
        }
    }

    private fun paired(devices: List<Device>) = devices.filter { it.localKey != null }

    private fun failed(reason: QuickActionResult.Reason, message: String) = QuickActionResult.Failed(reason, message)

    private fun refuse(reason: QuickActionResult.Reason, message: String): Nothing = throw QuickActionException(failed(reason, message))

    private companion object {
        const val FIRST_ANSWER_MS = 4_000L
        const val SERVER_TIMEOUT_MS = 10_000L
    }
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
