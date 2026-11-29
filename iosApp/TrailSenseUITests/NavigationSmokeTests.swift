import XCTest

final class NavigationSmokeTests: XCTestCase {
    @MainActor
    func testOpenMeasurementSettingsFromTheToolsTab() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments += ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        app.launch()

        func control(_ label: String) -> XCUIElement {
            app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
        }
        let settings = control("Settings")
        XCTAssertTrue(settings.waitForExistence(timeout: 45), app.debugDescription)
        settings.tap()
        let measurements = control("Measurements")
        XCTAssertTrue(measurements.waitForExistence(timeout: 10), app.debugDescription)
        measurements.tap()
        XCTAssertTrue(control("Distance").waitForExistence(timeout: 10), app.debugDescription)

        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "Measurement settings"
        screenshot.lifetime = .keepAlways
        add(screenshot)
    }
}
