package com.kodraliu.localrock.shared.vacuum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CameraStatusBitsTest {

    // Synthetic camera_status fixture constructed from bit positions:
    // camera enabled (bit 0), monitor privacy (bit 5), video setting (bit 8), and two-key activation (bit 13).
    private val baseWithoutObstacleConsent =
        CAMERA_BIT_ENABLED or (1 shl 5) or (1 shl 8) or (1 shl 13)

    // Same synthetic fixture with obstacle photos (bit 10) and obstacle-photo privacy consent (bit 11) enabled.
    private val baseWithObstaclePhotos =
        baseWithoutObstacleConsent or CAMERA_BIT_OBSTACLE_PHOTOS or CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY

    private val expectedAllPetAndObstacleBits =
        baseWithObstaclePhotos or CAMERA_BIT_PET_MODE or CAMERA_BIT_PET_ALERT_SHOWN or CAMERA_BIT_PET_SNAPSHOT

    @Test
    fun turning_on_pet_mode_sets_pet_and_alert_bits_and_auto_enables_pet_snaps_only_when_obstacle_photos_are_on() {
        val withoutObstacle = withPetModeEnabled(baseWithoutObstacleConsent, enabled = true)
        assertTrue((withoutObstacle and CAMERA_BIT_PET_MODE) != 0)
        assertTrue((withoutObstacle and CAMERA_BIT_PET_ALERT_SHOWN) != 0)
        assertFalse((withoutObstacle and CAMERA_BIT_PET_SNAPSHOT) != 0)
        // Never sets obstacle photo privacy consent (bit 11) or clears two-key video activation (bit 13).
        assertFalse((withoutObstacle and CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY) != 0)
        assertEquals(1 shl 13, withoutObstacle and (1 shl 13))

        val withObstacle = withPetModeEnabled(baseWithObstaclePhotos, enabled = true)
        assertEquals(expectedAllPetAndObstacleBits, withObstacle)
        assertTrue((withObstacle and CAMERA_BIT_PET_MODE) != 0)
        assertTrue((withObstacle and CAMERA_BIT_PET_SNAPSHOT) != 0)
    }

    @Test
    fun turning_off_pet_mode_clears_pet_mode_and_pet_snaps_while_preserving_other_bits() {
        val off = withPetModeEnabled(expectedAllPetAndObstacleBits, enabled = false)
        assertEquals(baseWithObstaclePhotos or CAMERA_BIT_PET_ALERT_SHOWN, off)
        assertFalse((off and CAMERA_BIT_PET_MODE) != 0)
        assertFalse((off and CAMERA_BIT_PET_SNAPSHOT) != 0)
        assertTrue((off and CAMERA_BIT_OBSTACLE_PHOTOS) != 0)
    }

    @Test
    fun enabling_obstacle_photos_requires_explicit_privacy_consent_when_bit_2048_is_unset() {
        assertFailsWith<IllegalArgumentException> {
            withObstaclePhotosEnabled(baseWithoutObstacleConsent, enabled = true, grantPrivacyConsent = false)
        }

        val consented = withObstaclePhotosEnabled(baseWithoutObstacleConsent, enabled = true, grantPrivacyConsent = true)
        assertTrue((consented and CAMERA_BIT_OBSTACLE_PHOTOS) != 0)
        assertTrue((consented and CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY) != 0)

        // Once bit 2048 is already recorded on the robot, re-enabling obstacle photos does not need a new consent grant.
        val turnedOff = withObstaclePhotosEnabled(consented or CAMERA_BIT_PET_MODE or CAMERA_BIT_PET_SNAPSHOT, enabled = false)
        assertFalse((turnedOff and CAMERA_BIT_OBSTACLE_PHOTOS) != 0)
        assertFalse((turnedOff and CAMERA_BIT_PET_SNAPSHOT) != 0)
        assertTrue((turnedOff and CAMERA_BIT_OBSTACLE_PHOTO_PRIVACY) != 0)
        assertTrue((turnedOff and CAMERA_BIT_PET_MODE) != 0)

        val reEnabled = withObstaclePhotosEnabled(turnedOff, enabled = true, grantPrivacyConsent = false)
        assertTrue((reEnabled and CAMERA_BIT_OBSTACLE_PHOTOS) != 0)
    }

    @Test
    fun pet_snaps_requires_both_pet_mode_and_obstacle_photos_and_read_only_bit_15_is_always_masked_off() {
        val withReadOnlyBit15 = baseWithoutObstacleConsent or (1 shl 15)
        val noPrereqs = withPetSnapshotEnabled(withReadOnlyBit15, enabled = true)
        assertFalse((noPrereqs and CAMERA_BIT_PET_SNAPSHOT) != 0)
        assertEquals(0, noPrereqs and (1 shl 15))

        val petOnly = withPetSnapshotEnabled(baseWithoutObstacleConsent or CAMERA_BIT_PET_MODE, enabled = true)
        assertFalse((petOnly and CAMERA_BIT_PET_SNAPSHOT) != 0)

        val obstacleOnly = withPetSnapshotEnabled(baseWithObstaclePhotos, enabled = true)
        assertFalse((obstacleOnly and CAMERA_BIT_PET_SNAPSHOT) != 0)

        val bothReady = withPetSnapshotEnabled((baseWithObstaclePhotos or CAMERA_BIT_PET_MODE) or (1 shl 15), enabled = true)
        assertTrue((bothReady and CAMERA_BIT_PET_SNAPSHOT) != 0)
        assertEquals(0, bothReady and (1 shl 15))

        val snapsOff = withPetSnapshotEnabled(bothReady, enabled = false)
        assertFalse((snapsOff and CAMERA_BIT_PET_SNAPSHOT) != 0)
        assertTrue((snapsOff and CAMERA_BIT_PET_MODE) != 0)
        assertTrue((snapsOff and CAMERA_BIT_OBSTACLE_PHOTOS) != 0)
    }

    @Test
    fun robot_settings_exposes_camera_status_flags_safely_when_null_or_populated() {
        val none = RobotSettings(cameraStatus = null)
        assertFalse(none.petModeEnabled)
        assertFalse(none.obstaclePhotosEnabled)
        assertFalse(none.obstaclePhotoPrivacyAgreed)
        assertFalse(none.petSnapsEnabled)

        val full = RobotSettings(cameraStatus = expectedAllPetAndObstacleBits)
        assertTrue(full.petModeEnabled)
        assertTrue(full.obstaclePhotosEnabled)
        assertTrue(full.obstaclePhotoPrivacyAgreed)
        assertTrue(full.petSnapsEnabled)
    }
}
