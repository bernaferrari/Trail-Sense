import ActivityKit
import Foundation
import TrailSenseShared

final class BacktrackLiveActivity: IosBacktrackActivity {
    private var pending: Task<Void, Never>?

    private func enqueue(_ operation: @escaping @MainActor () async -> Void) {
        // Keep a rapid stop/start from ending the new recording's activity.
        DispatchQueue.main.async {
            let previous = self.pending
            self.pending = Task { @MainActor in
                await previous?.value
                await operation()
            }
        }
    }

    func start() {
        enqueue {
            guard ActivityAuthorizationInfo().areActivitiesEnabled,
                  Activity<BacktrackAttributes>.activities.isEmpty else { return }
            do {
                _ = try Activity.request(
                    attributes: BacktrackAttributes(startedAt: Date()),
                    content: ActivityContent(state: .init(), staleDate: nil),
                    pushType: nil
                )
            } catch {
                NSLog("Trail Sense could not start the Backtrack Live Activity: %@", error.localizedDescription)
            }
        }
    }

    func update(distance: String, elevation: String?) {
        enqueue {
            let state = BacktrackAttributes.ContentState(distance: distance, elevation: elevation)
            for activity in Activity<BacktrackAttributes>.activities where activity.content.state != state {
                await activity.update(ActivityContent(state: state, staleDate: nil))
            }
        }
    }

    func end() {
        enqueue {
            for activity in Activity<BacktrackAttributes>.activities {
                await activity.end(nil, dismissalPolicy: .immediate)
            }
        }
    }
}
