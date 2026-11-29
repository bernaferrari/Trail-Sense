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
    }
}
