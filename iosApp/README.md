# iOS app

The iOS host runs the shared Compose Multiplatform UI and Navigation 3 shell. User data is stored locally in the app container using Room and bundled SQLite. The project targets iOS 26 and later.

Open `TrailSense.xcodeproj` in Xcode and run the `TrailSense` scheme on an iOS simulator or device. The build invokes Gradle to compile and embed the shared Compose framework; CocoaPods is not required. `project.yml` is the XcodeGen source for the checked-in project. After changing it, run `xcodegen generate --spec iosApp/project.yml` from the repository root.

Use Product > Test in the `TrailSense` scheme on an iPhone simulator to run the host tests. XCTest checks the installed app's permissions and background modes. XCUITest launches the app, opens Settings > Measurements, and attaches a screenshot of the units screen. These tests do not verify hardware readings or lock-screen delivery.

On iPhones with motion access, the hourly step chart uses up to seven days of Core Motion history. Recorded sessions stay in the app database. Hours outside hardware coverage or without an available reading use the app's recorded steps.

Backtrack start, stop, and spot-marking controls run as app intents rather than writable external URLs. Recording uses measured device locations only, rejecting stale, future, or invalid fixes. Automated coverage includes common action serialization tests, an iOS simulator workflow that records through the production Room path/place repositories and verifies that fixes after Stop are not persisted across reopening, host widget-embedding tests, and navigation smoke tests. Automated simulator coverage cannot prove Live Activity lock-screen delivery or control behavior.

Turn Back, water boil, sunrise, and sunset reminders use local user notifications when alarm mode is off and AlarmKit when it is on. Switching modes or cancelling a group clears that group's pending entries in both backends without clearing unrelated reminders. Sunrise and sunset scheduling is rolling coverage: up to 28 upcoming notification slots per group or 7 AlarmKit slots per group, replenished when the app refreshes the service; it is not an indefinite perpetual alarm guarantee. The exact OS capacity is device- and OS-dependent, so a partial or rejected batch is reported as unsuccessful rather than accepted. Simulator tests verify scheduling logic and host integration, not locked-screen alert delivery.

A reproducible physical-device checklist is:

1. Start Backtrack from a control, walk with the phone locked, and see distance advance.
2. Mark a spot, verify that the place is saved, stop Backtrack, and confirm no later points are appended.
3. Relaunch offline and confirm the path and spot persist with no orphaned Live Activity.
4. Schedule Turn Back with notifications enabled, lock the phone, and verify both reminders arrive; cancel it and verify neither arrives later.
5. Repeat Turn Back and the water boil timer with AlarmKit enabled, including cancellation before the scheduled time.
6. Enable sunrise or sunset alerts in each delivery mode and verify the next scheduled reminder; disable it and verify the pending reminder is removed.

Any missing control, permission failure without a labeled accessible error, later recorded point, missing saved data, stale activity, resurrected cancelled reminder, or reminder from the wrong backend is a failure. No compatible physical iPhone walk or locked-device alert delivery has been performed or claimed.
