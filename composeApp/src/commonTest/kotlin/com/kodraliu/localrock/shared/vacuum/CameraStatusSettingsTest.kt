package com.kodraliu.localrock.shared.vacuum

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CameraStatusSettingsTest {

    @Test
    fun parses_array_and_primitive_replies() {
        val fromArray = parseCameraStatus(Json.parseToJsonElement("[5121]"))!!
        assertEquals(5121, fromArray.raw)
        assertTrue(fromArray.reactiveAvoidance)
        assertFalse(fromArray.petMode)
        assertTrue(fromArray.obstaclePhotos)

        val live4513 = parseCameraStatus(Json.parseToJsonElement("[4513]"))!!
        assertEquals(4513, live4513.raw)
        assertTrue(live4513.reactiveAvoidance)
        assertFalse(live4513.obstaclePhotos)

        val fromPrimitive = parseCameraStatus(Json.parseToJsonElement("385"))!!
        assertEquals(385, fromPrimitive.raw)

        assertNull(parseCameraStatus(Json.parseToJsonElement("-1")))
        assertNull(parseCameraStatus(Json.parseToJsonElement("\"unknown_method\"")))
        assertNull(parseCameraStatus(null))
    }

    @Test
    fun preserves_unrelated_and_readonly_bits_across_updates() {
        // Bit 15 (mechanical camera read-only) + bits 5,7,8 set alongside reactive avoidance.
        val initial = CameraStatusSettings((1 shl 15) or (1 shl 8) or (1 shl 5) or CAMERA_BIT_REACTIVE_AVOIDANCE)
        val toggled = initial.withPetMode(true).withObstaclePhotos(true).withPetMode(false)
        assertTrue((toggled.raw and CAMERA_BIT_MECHANICAL_READONLY) != 0)
        assertTrue((toggled.raw and (1 shl 8)) != 0)
        assertTrue((toggled.raw and (1 shl 5)) != 0)
        assertTrue(toggled.reactiveAvoidance)
        assertTrue(toggled.obstaclePhotos)
        assertFalse(toggled.petMode)
    }

    @Test
    fun enforces_plugin_dependency_rules_for_photos_and_pet_snapshot() {
        val full = CameraStatusSettings(0).withPetSnapshot(true)
        assertTrue(full.reactiveAvoidance)
        assertTrue(full.petMode)
        assertTrue(full.obstaclePhotos)
        assertTrue(full.petSnapshot)

        // Turning off pet mode clears pet snapshot but keeps reactive avoidance + obstacle photos.
        val noPet = full.withPetMode(false)
        assertFalse(noPet.petMode)
        assertFalse(noPet.petSnapshot)
        assertTrue(noPet.reactiveAvoidance)
        assertTrue(noPet.obstaclePhotos)

        // Turning off reactive avoidance clears both obstacle photos and pet snapshot.
        val noAvoidance = full.withReactiveAvoidance(false)
        assertFalse(noAvoidance.reactiveAvoidance)
        assertFalse(noAvoidance.obstaclePhotos)
        assertFalse(noAvoidance.petSnapshot)
        assertTrue(noAvoidance.petMode)
    }

    @Test
    fun pet_snapshot_gate_requires_bits_50_and_52() {
        // Bit 50 alone -> false; bit 52 alone -> false; both -> true.
        val bit50 = (1L shl (50 - 48)).toString(16) + "0".repeat(12)
        val bit52 = (1L shl (52 - 52)).toString(16) + "0".repeat(13)
        val both = ((1L shl (50 - 48)) or (1L shl (52 - 48))).toString(16) + "0".repeat(12)
        assertFalse(isPetSnapshotSupported(bit50))
        assertFalse(isPetSnapshotSupported(bit52))
        assertTrue(isPetSnapshotSupported(both))
    }
}
