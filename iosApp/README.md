# iOS app

The iOS host runs the shared Compose Multiplatform UI and Navigation 3 shell. User data is stored locally in the app container using Room and bundled SQLite. The project targets iOS 26 and later.

Open `TrailSense.xcodeproj` in Xcode and run the `TrailSense` scheme on an iOS simulator or device. The build invokes Gradle to compile and embed the shared Compose framework; CocoaPods is not required. `project.yml` is the XcodeGen source for the checked-in project. After changing it, run `xcodegen generate --spec iosApp/project.yml` from the repository root.

Use Product > Test in the `TrailSense` scheme on an iPhone simulator to run the host tests. XCTest checks the installed app's permissions and background modes. XCUITest launches the app, opens Settings > Measurements, and attaches a screenshot of the units screen. These tests do not verify hardware readings or lock-screen delivery.

On iPhones with motion access, the hourly step chart uses up to seven days of Core Motion history. Recorded sessions stay in the app database. Hours outside hardware coverage or without an available reading use the app's recorded steps.

Backtrack start, stop, and spot-marking controls run as app intents rather than writable external URLs. Recording uses measured device locations only, rejecting stale, future, or invalid fixes. Host tests verify that the widget extension is embedded; lock-screen delivery and controls still need verification on a physical device.
