import AppIntents

struct TrailSenseShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: StartBacktrackIntent(),
            phrases: ["Start Backtrack in \(.applicationName)"],
            shortTitle: "Start Backtrack",
            systemImageName: "point.topleft.down.to.point.bottomright.curvepath"
        )
        AppShortcut(
            intent: SaveSpotIntent(),
            phrases: ["Save this spot in \(.applicationName)"],
            shortTitle: "Save This Spot",
            systemImageName: "mappin"
        )
    }
}
