package com.kodraliu.localrock.shared.vacuum.camera

/** Official remote viewing capability is separate from LocalRock compatibility. */
enum class CameraModelSupport {
    UNAVAILABLE, TESTED, EXPERIMENTAL,

    /** Driving has been confirmed, but video in LocalRock still needs the testing opt-in. */
    EXPERIMENTAL_WITH_CONTROLS;

    val showsVideoEntry: Boolean get() = this != UNAVAILABLE
    val requiresOptIn: Boolean get() = this == EXPERIMENTAL || this == EXPERIMENTAL_WITH_CONTROLS
    val allowsRobotControls: Boolean get() = this == TESTED || this == EXPERIMENTAL_WITH_CONTROLS

    /** On a docked S7 MaxV the viewer waits for Go before connecting video. */
    val startsVideoOffDock: Boolean get() = this == TESTED

    fun canConnect(testingEnabled: Boolean): Boolean =
        this == TESTED || (requiresOptIn && testingEnabled)
}

// Exact model IDs only: related names and obstacle-avoidance sensors do not imply
// remote viewing. Sources and the procedure for extending this list are in
// docs/camera-live-view.md. Official support does not verify LocalRock's protocol.
private val experimentalVideoModels = setOf(
    "roborock.vacuum.a10",  // S6 MaxV
    "roborock.vacuum.a97",  // S8 MaxV Ultra
    "roborock.vacuum.a87",  // Qrevo MaxV
    "roborock.vacuum.a117", // Qrevo Master
    "roborock.vacuum.a21",  // Qrevo Slim
    "roborock.vacuum.a135", // Qrevo Curv
    "roborock.vacuum.a156", // Qrevo Edge
    "roborock.vacuum.a147", // Saros 10
    "roborock.vacuum.a144", // Saros 10R
    "roborock.vacuum.a296", // Saros 20 Neo; also reported by the Qrevo Edge 3 Pro
    "roborock.vacuum.a245", // Qrevo Curv 2 Flow
    "roborock.vacuum.a185", // Qrevo CurvX
    "roborock.vacuum.a197", // Qrevo EdgeT (#179)
    "roborock.vacuum.a232", // Saros 10R Complete (EU) (#182)
    "roborock.vacuum.a307", // Saros 20 Flow Complete (#200)
    "roborock.vacuum.a328", // Qrevo Edge 2 Flow (#175)
    "roborock.vacuum.a298", // Qrevo Edge 2 / QX Revo Ultra 2
)

private val experimentalVideoModelsWithControls = setOf(
    "roborock.vacuum.a288", // Saros 20
)

fun cameraModelSupport(model: String?): CameraModelSupport = when (model) {
    "roborock.vacuum.a27" -> CameraModelSupport.TESTED
    in experimentalVideoModels -> CameraModelSupport.EXPERIMENTAL
    in experimentalVideoModelsWithControls -> CameraModelSupport.EXPERIMENTAL_WITH_CONTROLS
    else -> CameraModelSupport.UNAVAILABLE
}

fun experimentalCameraSupported(model: String?): Boolean = cameraModelSupport(model).showsVideoEntry
