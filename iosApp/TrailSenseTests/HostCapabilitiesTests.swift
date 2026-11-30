import XCTest

final class HostCapabilitiesTests: XCTestCase {
    func testInstalledAppDeclaresPermissionsUsedBySharedTools() {
        let app = Bundle.main
        XCTAssertEqual(app.bundleIdentifier, "com.kylecorry.trailsense.ios")
        for key in [
            "NSAlarmKitUsageDescription", "NSCameraUsageDescription", "NSMotionUsageDescription",
            "NSLocationWhenInUseUsageDescription", "NSPhotoLibraryUsageDescription"
        ] {
            let reason = app.object(forInfoDictionaryKey: key) as? String
            XCTAssertFalse(reason?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true, key)
        }
        XCTAssertEqual(app.object(forInfoDictionaryKey: "NSSupportsLiveActivities") as? Bool, true)
        let modes = app.object(forInfoDictionaryKey: "UIBackgroundModes") as? [String]
        XCTAssertTrue(modes?.contains("location") == true)
        XCTAssertTrue(modes?.contains("audio") == true)
    }

    func testBacktrackWidgetIsEmbedded() {
        let url = Bundle.main.builtInPlugInsURL?.appendingPathComponent("BacktrackWidget.appex")
        let widget = url.flatMap { Bundle(url: $0) }
        XCTAssertEqual(widget?.bundleIdentifier, "com.kylecorry.trailsense.ios.backtrack")
        let extensionInfo = widget?.object(forInfoDictionaryKey: "NSExtension") as? [String: Any]
        XCTAssertEqual(extensionInfo?["NSExtensionPointIdentifier"] as? String, "com.apple.widgetkit-extension")
    }
}
