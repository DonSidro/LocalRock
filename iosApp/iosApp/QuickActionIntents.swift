import AppIntents
import ComposeApp

// Siri, Shortcuts and Spotlight actions. They run in the app's own process, in the background,
// without opening it; the work is done by the shared Kotlin `QuickActions`, which also backs the
// Android launcher shortcuts.

// MARK: - Entities

struct RobotEntity: AppEntity {
    static let typeDisplayRepresentation: TypeDisplayRepresentation = "Robot"
    static let defaultQuery = RobotQuery()

    let id: String
    let duid: String
    let name: String

    init(duid: String, name: String) {
        self.id = "\(duid)/\(name)"
        self.duid = duid
        self.name = name
    }

    /// The name is kept in the id, for rooms and routines too, so a saved shortcut works without
    /// asking the robot or the server first: a duid never holds a "/", a name may.
    init?(id: String) {
        let parts = id.split(separator: "/", maxSplits: 1, omittingEmptySubsequences: false)
        guard parts.count == 2, !parts[0].isEmpty else { return nil }
        self.init(duid: String(parts[0]), name: String(parts[1]))
    }

    var displayRepresentation: DisplayRepresentation { DisplayRepresentation(title: "\(name)") }
}

struct RobotQuery: EntityQuery {
    func entities(for identifiers: [RobotEntity.ID]) async throws -> [RobotEntity] {
        identifiers.compactMap(RobotEntity.init(id:))
    }

    func suggestedEntities() async throws -> [RobotEntity] {
        try await ask { try await LocalRock.container.quickActions.robots() }
            .map { RobotEntity(duid: $0.duid, name: $0.name) }
    }
}

/// Splits a `<duid>/<number>/<name>` id.
private func splitEntityId(_ id: String) -> (duid: String, number: Int64, name: String)? {
    let parts = id.split(separator: "/", maxSplits: 2, omittingEmptySubsequences: false)
    guard parts.count == 3, !parts[0].isEmpty, let number = Int64(parts[1]) else { return nil }
    return (String(parts[0]), number, String(parts[2]))
}

struct RoomEntity: AppEntity {
    static let typeDisplayRepresentation: TypeDisplayRepresentation = "Room"
    static let defaultQuery = RoomQuery()

    let id: String
    let duid: String
    let segmentId: Int32
    let name: String

    init(duid: String, segmentId: Int32, name: String) {
        self.id = "\(duid)/\(segmentId)/\(name)"
        self.duid = duid
        self.segmentId = segmentId
        self.name = name
    }

    init?(id: String) {
        guard let (duid, number, name) = splitEntityId(id), let segment = Int32(exactly: number) else { return nil }
        self.init(duid: duid, segmentId: segment, name: name)
    }

    var displayRepresentation: DisplayRepresentation { DisplayRepresentation(title: "\(name)") }
}

struct RoomQuery: EntityQuery {
    /// Rooms are listed for the robot picked in the same action, else for the robot opened last.
    /// The dependency is nil until a robot is picked.
    @IntentParameterDependency<CleanRoomsIntent>(\.$robot) var cleanRooms

    func entities(for identifiers: [RoomEntity.ID]) async throws -> [RoomEntity] {
        identifiers.compactMap(RoomEntity.init(id:))
    }

    func suggestedEntities() async throws -> [RoomEntity] {
        try await ask { try await LocalRock.container.quickActions.rooms(duid: cleanRooms?.robot.duid) }
            .map { RoomEntity(duid: $0.duid, segmentId: $0.segmentId, name: $0.name) }
    }
}

struct RoutineEntity: AppEntity {
    static let typeDisplayRepresentation: TypeDisplayRepresentation = "Routine"
    static let defaultQuery = RoutineQuery()

    let id: String
    let duid: String
    let sceneId: Int64
    let name: String

    init(duid: String, sceneId: Int64, name: String) {
        self.id = "\(duid)/\(sceneId)/\(name)"
        self.duid = duid
        self.sceneId = sceneId
        self.name = name
    }

    init?(id: String) {
        guard let (duid, sceneId, name) = splitEntityId(id) else { return nil }
        self.init(duid: duid, sceneId: sceneId, name: name)
    }

    var displayRepresentation: DisplayRepresentation { DisplayRepresentation(title: "\(name)") }
}

struct RoutineQuery: EntityQuery {
    func entities(for identifiers: [RoutineEntity.ID]) async throws -> [RoutineEntity] {
        identifiers.compactMap(RoutineEntity.init(id:))
    }

    /// The routines of every robot in the home.
    func suggestedEntities() async throws -> [RoutineEntity] {
        let quick = LocalRock.container.quickActions
        var routines: [RoutineEntity] = []
        for robot in try await ask({ try await quick.robots() }) {
            routines += try await ask { try await quick.routines(duid: robot.duid) }
                .map { RoutineEntity(duid: $0.duid, sceneId: $0.sceneId, name: $0.name) }
        }
        return routines
    }
}

// MARK: - Running

/// A failed action: Siri says the message, and a Shortcuts automation stops at this step.
struct QuickActionFailure: Error, CustomLocalizedStringResourceConvertible {
    let message: String
    var localizedStringResource: LocalizedStringResource { "\(message)" }
}

/// Calls the shared code. An error from Kotlin must not leave the app as it is: it holds a Kotlin
/// object, which iOS can't pass on to Siri or Shortcuts, and the app would crash on it.
private func ask<T>(_ question: () async throws -> T) async throws -> T {
    do {
        return try await question()
    } catch {
        throw QuickActionFailure(message: error.localizedDescription)
    }
}

private func run(_ action: QuickAction, duid: String?) async throws -> QuickActionResult {
    try await ask { try await LocalRock.container.quickActions.run(request: QuickActionRequest(action: action, duid: duid)) }
}

private func reply(_ result: QuickActionResult) throws -> some IntentResult & ProvidesDialog {
    if result is QuickActionResultFailed { throw QuickActionFailure(message: result.message) }
    return .result(dialog: IntentDialog(stringLiteral: result.message))
}

/// With several robots and none picked or opened last, Siri asks which one instead of failing.
private func run(_ action: QuickAction, robot: IntentParameter<RobotEntity?>) async throws -> some IntentResult & ProvidesDialog {
    let result = try await run(action, duid: robot.wrappedValue?.duid)
    if let failed = result as? QuickActionResultFailed, failed.reason == .chooseRobot, robot.wrappedValue == nil {
        throw robot.needsValueError("Which robot?")
    }
    return try reply(result)
}

// MARK: - Intents

struct StartCleaningIntent: AppIntent {
    static let title: LocalizedStringResource = "Start cleaning"
    static let description = IntentDescription("Starts a full clean, or resumes a paused one.")

    @Parameter(title: "Robot") var robot: RobotEntity?

    static var parameterSummary: some ParameterSummary { Summary("Start cleaning with \(\.$robot)") }

    func perform() async throws -> some IntentResult & ProvidesDialog {
        try await run(QuickActionStart.shared, robot: $robot)
    }
}

struct PauseCleaningIntent: AppIntent {
    static let title: LocalizedStringResource = "Pause cleaning"
    static let description = IntentDescription("Pauses the robot where it is.")

    @Parameter(title: "Robot") var robot: RobotEntity?

    static var parameterSummary: some ParameterSummary { Summary("Pause \(\.$robot)") }

    func perform() async throws -> some IntentResult & ProvidesDialog {
        try await run(QuickActionPause.shared, robot: $robot)
    }
}

struct SendHomeIntent: AppIntent {
    static let title: LocalizedStringResource = "Send robot home"
    static let description = IntentDescription("Sends the robot back to its dock.")

    @Parameter(title: "Robot") var robot: RobotEntity?

    static var parameterSummary: some ParameterSummary { Summary("Send \(\.$robot) home") }

    func perform() async throws -> some IntentResult & ProvidesDialog {
        try await run(QuickActionDock.shared, robot: $robot)
    }
}

struct CleanRoomsIntent: AppIntent {
    static let title: LocalizedStringResource = "Clean rooms"
    static let description = IntentDescription("Cleans the rooms you pick, in that order.")

    @Parameter(title: "Rooms") var rooms: [RoomEntity]?
    @Parameter(title: "Robot") var robot: RobotEntity?

    static var parameterSummary: some ParameterSummary { Summary("Clean \(\.$rooms) with \(\.$robot)") }

    func perform() async throws -> some IntentResult & ProvidesDialog {
        guard let rooms, let duid = rooms.first?.duid else {
            // iOS shows nothing at all when the list it is about to offer can't be loaded, but it
            // does show an error from here. That is also why the parameter is optional.
            _ = try await ask { try await LocalRock.container.quickActions.rooms(duid: robot?.duid) }
            throw $rooms.needsValueError("Which rooms?")
        }
        guard rooms.allSatisfy({ $0.duid == duid }), robot.map({ $0.duid == duid }) ?? true else {
            throw QuickActionFailure(message: "Those rooms belong to another robot. Pick the rooms again.")
        }
        let action = QuickActionCleanRooms(segmentIds: rooms.map { KotlinInt(int: $0.segmentId) })
        return try reply(try await run(action, duid: duid))
    }
}

struct RunRoutineIntent: AppIntent {
    static let title: LocalizedStringResource = "Run routine"
    static let description = IntentDescription("Runs a routine saved on your LocalRock server.")

    @Parameter(title: "Routine") var routine: RoutineEntity?

    static var parameterSummary: some ParameterSummary { Summary("Run \(\.$routine)") }

    func perform() async throws -> some IntentResult & ProvidesDialog {
        guard let routine else {
            // Loaded here first for the same reason as the rooms above.
            _ = try await RoutineQuery().suggestedEntities()
            throw $routine.needsValueError("Which routine?")
        }
        return try reply(try await run(QuickActionRunRoutine(sceneId: routine.sceneId), duid: routine.duid))
    }
}

// MARK: - Siri phrases

struct LocalRockShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: StartCleaningIntent(),
            phrases: ["Start cleaning with \(.applicationName)", "Start \(.applicationName)"],
            shortTitle: "Start cleaning",
            systemImageName: "play.fill"
        )
        AppShortcut(
            intent: PauseCleaningIntent(),
            phrases: ["Pause \(.applicationName)", "Pause cleaning with \(.applicationName)"],
            shortTitle: "Pause",
            systemImageName: "pause.fill"
        )
        AppShortcut(
            intent: SendHomeIntent(),
            phrases: ["Send \(.applicationName) home", "Dock \(.applicationName)"],
            shortTitle: "Send home",
            systemImageName: "house.fill"
        )
        AppShortcut(
            intent: CleanRoomsIntent(),
            phrases: ["Clean rooms with \(.applicationName)"],
            shortTitle: "Clean rooms",
            systemImageName: "square.split.2x2"
        )
        AppShortcut(
            intent: RunRoutineIntent(),
            phrases: ["Run a \(.applicationName) routine"],
            shortTitle: "Run routine",
            systemImageName: "list.bullet"
        )
    }
}
