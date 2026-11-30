import AlarmKit
import XCTest
import TrailSenseShared
@testable import Trail_Sense

@available(iOS 26, *)
@MainActor
final class ReminderSchedulerTests: XCTestCase {
    private struct Failure: Error {}

    private final class Completion: NSObject, IosAlarmCompletion {
        let expectation: XCTestExpectation
        private(set) var scheduled: Bool?

        init(_ expectation: XCTestExpectation) { self.expectation = expectation }

        func complete(scheduled: Bool) {
            self.scheduled = scheduled
            expectation.fulfill()
        }
    }

    private final class Store {
        var notifications: [String: String] = [:]
        var alarms: [UUID: String] = [:]
        var notificationAuthorized = true
        var alarmAuthorized = true
        var alarmAuthorizationState = AlarmManager.AuthorizationState.authorized
        var failAlarmCancellation = false
        var failSecondAlarm = false
        var alarmInstallCalls = 0
    }

    private func makeScheduler(_ store: Store, notificationGate: (() async throws -> Bool)? = nil) -> TurnBackScheduler {
        TurnBackScheduler(
            authorizeNotifications: notificationGate ?? { store.notificationAuthorized },
            addNotification: { id, title, _ in store.notifications[id] = title },
            removeNotifications: { ids in ids.forEach { store.notifications.removeValue(forKey: $0) } },
            pendingNotificationIDs: { Array(store.notifications.keys) },
            authorizeAlarms: { store.alarmAuthorized },
            alarmAuthorizationState: { store.alarmAuthorizationState },
            installAlarm: { id, title, _ in
                store.alarmInstallCalls += 1
                if store.failSecondAlarm && store.alarmInstallCalls == 2 { throw Failure() }
                store.alarms[id] = title
            },
            cancelAlarm: { id in
                if store.failAlarmCancellation { throw Failure() }
                store.alarms.removeValue(forKey: id)
            },
            installedAlarmIDs: { Array(store.alarms.keys) }
        )
    }

    private func reminder(secondsFromNow seconds: TimeInterval = 3600, title: String = "Reminder") -> IosReminder {
        IosReminder(atMillis: Int64(Date().addingTimeInterval(seconds).timeIntervalSince1970 * 1_000), title: title)
    }

    @discardableResult
    private func submit(
        _ scheduler: TurnBackScheduler,
        group: String,
        reminders: [IosReminder],
        useAlarm: Bool,
        description: String
    ) -> Completion {
        let expectation = expectation(description: description)
        let completion = Completion(expectation)
        scheduler.replace(group: group, reminders: reminders, useAlarm: useAlarm, completion: completion)
        return completion
    }

    private func replace(
        _ scheduler: TurnBackScheduler,
        group: String,
        reminders: [IosReminder],
        useAlarm: Bool
    ) async -> Bool? {
        let completion = submit(scheduler, group: group, reminders: reminders, useAlarm: useAlarm, description: "replace \(group)")
        await fulfillment(of: [completion.expectation], timeout: 2)
        return completion.scheduled
    }

    func testNotificationModeUsesStableSlotsAndLeavesUnrelatedSunGroup() async {
        let store = Store()
        store.notifications["astronomy-service-sunrise-alerts-0"] = "Sunrise"
        let scheduler = makeScheduler(store)

        let accepted = await replace(scheduler, group: "test-notifications", reminders: [reminder()], useAlarm: false)

        XCTAssertEqual(accepted, true)
        XCTAssertEqual(store.notifications["test-notifications-0"], "Reminder")
        XCTAssertEqual(store.notifications["astronomy-service-sunrise-alerts-0"], "Sunrise")
        XCTAssertTrue(store.alarms.isEmpty)
    }

    func testFixedAlarmIDsAreRemovedWhenWaterChangesModesAndTurnBackIsIsolated() async {
        let store = Store()
        store.notifications["astronomy-service-sunrise-alerts-0"] = "Sunrise"
        let scheduler = makeScheduler(store)
        let waterID = UUID(uuidString: "D1638220-B8A2-4120-8F52-29B7B007CD03")!
        let turnBackID = UUID(uuidString: "D1638220-B8A2-4120-8F52-29B7B007CD01")!
        let returnID = UUID(uuidString: "D1638220-B8A2-4120-8F52-29B7B007CD02")!

        let waterAlarmAccepted = await replace(scheduler, group: "water-boil", reminders: [reminder()], useAlarm: true)
        let turnBackAccepted = await replace(scheduler, group: "turn-back", reminders: [reminder(), reminder()], useAlarm: true)
        XCTAssertEqual(waterAlarmAccepted, true)
        XCTAssertEqual(turnBackAccepted, true)
        XCTAssertEqual(Set(store.alarms.keys), [waterID, turnBackID, returnID])

        let waterNotificationAccepted = await replace(scheduler, group: "water-boil", reminders: [reminder()], useAlarm: false)
        XCTAssertEqual(waterNotificationAccepted, true)
        XCTAssertNil(store.alarms[waterID])
        XCTAssertEqual(Set(store.alarms.keys), [turnBackID, returnID])
        XCTAssertNotNil(store.notifications["water-boil-0"])

        let waterClearAccepted = await replace(scheduler, group: "water-boil", reminders: [], useAlarm: false)
        XCTAssertEqual(waterClearAccepted, true)
        XCTAssertNil(store.notifications["water-boil-0"])
        XCTAssertEqual(Set(store.alarms.keys), [turnBackID, returnID])

        let turnBackClearAccepted = await replace(scheduler, group: "turn-back", reminders: [], useAlarm: false)
        XCTAssertEqual(turnBackClearAccepted, true)
        XCTAssertTrue(store.alarms.isEmpty)
        XCTAssertEqual(store.notifications["astronomy-service-sunrise-alerts-0"], "Sunrise")
    }

    func testFailedAlarmClearAcknowledgesFalseAndDoesNotClaimRemoval() async {
        let store = Store()
        let scheduler = makeScheduler(store)
        let installAccepted = await replace(scheduler, group: "water-boil", reminders: [reminder()], useAlarm: true)
        XCTAssertEqual(installAccepted, true)

        store.failAlarmCancellation = true
        let accepted = await replace(scheduler, group: "water-boil", reminders: [], useAlarm: false)

        XCTAssertEqual(accepted, false)
        XCTAssertEqual(store.alarms.count, 1)
    }

    func testDeniedNotificationAuthorizationInstallsNothing() async {
        let store = Store()
        store.notificationAuthorized = false
        let scheduler = makeScheduler(store)

        let accepted = await replace(scheduler, group: "denied-notifications", reminders: [reminder()], useAlarm: false)

        XCTAssertEqual(accepted, false)
        XCTAssertTrue(store.notifications.isEmpty)
    }

    func testPartialAlarmFailureRollsBackExactInsertedIDs() async {
        let store = Store()
        store.failSecondAlarm = true
        let scheduler = makeScheduler(store)

        let accepted = await replace(scheduler, group: "turn-back", reminders: [reminder(), reminder()], useAlarm: true)

        XCTAssertEqual(accepted, false)
        XCTAssertTrue(store.alarms.isEmpty)
    }

    func testCancellationDuringAuthorizationDoesNotInsertAndClearAcknowledges() async {
        final class Gate {
            var continuation: CheckedContinuation<Void, Never>?
        }
        let store = Store()
        let gate = Gate()
        let entered = expectation(description: "authorization entered")
        let scheduler = makeScheduler(store) {
            await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
                gate.continuation = continuation
                entered.fulfill()
            }
            return true
        }
        let group = "cancel-during-authorization"
        let original = submit(
            scheduler,
            group: group,
            reminders: [reminder()],
            useAlarm: false,
            description: "original completed"
        )

        await fulfillment(of: [entered], timeout: 1)
        let clear = submit(scheduler, group: group, reminders: [], useAlarm: false, description: "clear completed")
        gate.continuation?.resume()
        await fulfillment(of: [original.expectation, clear.expectation], timeout: 2)

        XCTAssertEqual(original.scheduled, false)
        XCTAssertEqual(clear.scheduled, true)
        XCTAssertTrue(store.notifications.isEmpty)
    }

    func testReminderExpiringWhileAuthorizationIsOpenDoesNotFireStale() async {
        final class Gate {
            var continuation: CheckedContinuation<Void, Never>?
        }
        let store = Store()
        let gate = Gate()
        let entered = expectation(description: "authorization entered")
        let scheduler = makeScheduler(store) {
            await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
                gate.continuation = continuation
                entered.fulfill()
            }
            return true
        }

        let completion = submit(
            scheduler,
            group: "expiry-during-authorization",
            reminders: [reminder(secondsFromNow: 0.2)],
            useAlarm: false,
            description: "expired replacement completed"
        )
        await fulfillment(of: [entered], timeout: 1)
        try? await Task.sleep(nanoseconds: 300_000_000)
        gate.continuation?.resume()
        await fulfillment(of: [completion.expectation], timeout: 2)

        XCTAssertEqual(completion.scheduled, false)
        XCTAssertTrue(store.notifications.isEmpty)
    }
}
