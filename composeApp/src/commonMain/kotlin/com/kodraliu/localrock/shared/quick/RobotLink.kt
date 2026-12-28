package com.kodraliu.localrock.shared.quick

import com.kodraliu.localrock.shared.vacuum.VacuumSession
import com.kodraliu.localrock.shared.vacuum.VacuumStatus
import com.kodraliu.localrock.shared.vacuum.appCharge
import com.kodraliu.localrock.shared.vacuum.appPause
import com.kodraliu.localrock.shared.vacuum.appSegmentClean
import com.kodraliu.localrock.shared.vacuum.appStart
import com.kodraliu.localrock.shared.vacuum.getCleanSequence
import com.kodraliu.localrock.shared.vacuum.getRoomMapping
import com.kodraliu.localrock.shared.vacuum.getStatus
import com.kodraliu.localrock.shared.vacuum.parseCleanSequence
import com.kodraliu.localrock.shared.vacuum.parseRoomMapping
import com.kodraliu.localrock.shared.vacuum.requireOk
import com.kodraliu.localrock.shared.vacuum.setCleanSequence

/**
 * The commands a quick action can send to one robot. Each call answers with the robot's reply or
 * throws: a timeout when the robot stays silent, [com.kodraliu.localrock.shared.vacuum.RobotCommandException]
 * when it refuses.
 */
internal interface RobotLink {
    suspend fun status(): VacuumStatus?
    suspend fun start()
    suspend fun pause()
    suspend fun dock()
    suspend fun resumeZoned()
    suspend fun resumeSegments()
    suspend fun cleanSegments(segmentIds: List<Int>, repeat: Int)

    /** Map segment -> room id, or null when the robot's answer could not be read. */
    suspend fun roomMapping(): Map<Int, Long>?
    suspend fun cleanSequence(): List<Int>
    suspend fun setCleanSequence(order: List<Int>)
    suspend fun close()
}

/** A [RobotLink] over a session of its own, which the caller has started. */
internal class SessionRobotLink(private val session: VacuumSession) : RobotLink {
    override suspend fun status(): VacuumStatus? = session.getStatus()
    override suspend fun start() { session.appStart().requireOk("app_start") }
    override suspend fun pause() { session.appPause().requireOk("app_pause") }
    override suspend fun dock() { session.appCharge().requireOk("app_charge") }
    override suspend fun resumeZoned() { session.sendCommand("resume_zoned_clean").requireOk("resume_zoned_clean") }
    override suspend fun resumeSegments() { session.sendCommand("resume_segment_clean").requireOk("resume_segment_clean") }

    override suspend fun cleanSegments(segmentIds: List<Int>, repeat: Int) {
        session.appSegmentClean(segmentIds, repeat).requireOk("app_segment_clean")
    }

    override suspend fun roomMapping(): Map<Int, Long>? {
        val response = session.getRoomMapping().requireOk("get_room_mapping")
        return parseRoomMapping(response.result).takeIf { response.result != null }
    }

    override suspend fun cleanSequence(): List<Int> = parseCleanSequence(session.getCleanSequence().result)
    override suspend fun setCleanSequence(order: List<Int>) { session.setCleanSequence(order).requireOk("set_clean_sequence") }
    override suspend fun close() = session.close()
}
