import AppIntents
import Foundation
#if TRAILSENSE_APP_HOST
import TrailSenseShared
#endif

// LiveActivityIntent runs in the app process, which owns the permission flow and the database.
struct StartBacktrackIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Start Backtrack"
    static let openAppWhenRun = true

    @MainActor func perform() async throws -> some IntentResult {
        #if TRAILSENSE_APP_HOST
        IosAppActionsKt.requestStartBacktrack()
        return .result()
        #else
        return try await requireTrailSenseHost()
        #endif
    }
}

struct StopBacktrackIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Stop Backtrack"
    static let openAppWhenRun = true

    @MainActor func perform() async throws -> some IntentResult {
        #if TRAILSENSE_APP_HOST
        IosAppActionsKt.requestStopBacktrack()
        return .result()
        #else
        return try await requireTrailSenseHost()
        #endif
    }
}

struct SaveSpotIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Save This Spot"
    static let openAppWhenRun = true

    @MainActor func perform() async throws -> some IntentResult {
        #if TRAILSENSE_APP_HOST
        IosAppActionsKt.requestSaveCurrentPlace()
        return .result()
        #else
        return try await requireTrailSenseHost()
        #endif
    }
}

#if !TRAILSENSE_APP_HOST
private func requireTrailSenseHost() async throws -> IntentResultContainer<Never, Never, Never, Never> {
    throw CocoaError(.featureUnsupported)
}
#endif
