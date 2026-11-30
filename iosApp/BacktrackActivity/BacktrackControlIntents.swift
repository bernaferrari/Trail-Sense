import AppIntents
import CoreLocation
import Foundation
#if TRAILSENSE_APP_HOST
import TrailSenseShared
#endif

private enum BacktrackIntentError: LocalizedError {
    case startFailed
    case locationPermissionDenied
    case locationUnavailable

    var errorDescription: String? {
        switch self {
        case .startFailed:
            return "Trail Sense could not start Backtrack. Check location permission and try again."
        case .locationPermissionDenied:
            return "Trail Sense needs location permission to save this spot."
        case .locationUnavailable:
            return "Trail Sense could not measure your current location."
        }
    }
}

// LiveActivityIntent runs in the app process, which owns the permission flow and the database.
struct StartBacktrackIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Start Backtrack"
    static var supportedModes: IntentModes { .foreground }

    @MainActor func perform() async throws -> some IntentResult {
        #if TRAILSENSE_APP_HOST
        let started = try await TrailSenseHost.shared.startBacktrack()
        guard started.boolValue else { throw BacktrackIntentError.startFailed }
        return .result()
        #else
        return try await requireTrailSenseHost()
        #endif
    }
}

struct StopBacktrackIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Stop Backtrack"
    static var supportedModes: IntentModes { .background }

    @MainActor func perform() async throws -> some IntentResult {
        #if TRAILSENSE_APP_HOST
        try await TrailSenseHost.shared.stopBacktrack()
        return .result()
        #else
        return try await requireTrailSenseHost()
        #endif
    }
}

struct SaveSpotIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Save This Spot"
    static var supportedModes: IntentModes { [.background, .foreground(.dynamic)] }

    @MainActor func perform() async throws -> some IntentResult {
        #if TRAILSENSE_APP_HOST
        switch CLLocationManager().authorizationStatus {
        case .notDetermined:
            try await continueInForeground()
            let granted = try await TrailSenseHost.shared.requestLocationPermission()
            guard granted.boolValue else {
                throw BacktrackIntentError.locationPermissionDenied
            }
        case .authorizedWhenInUse, .authorizedAlways:
            break
        case .denied, .restricted:
            throw BacktrackIntentError.locationPermissionDenied
        @unknown default:
            throw BacktrackIntentError.locationPermissionDenied
        }
        let marked = try await TrailSenseHost.shared.markSpot()
        guard marked.boolValue else { throw BacktrackIntentError.locationUnavailable }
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
