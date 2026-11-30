import ActivityKit
import Foundation

struct BacktrackAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        var distance: String?
        var elevation: String?
    }
    let startedAt: Date
}
