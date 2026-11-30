import AlarmKit
import Foundation
import SwiftUI
import TrailSenseShared
import UserNotifications

private enum ReminderSchedulerError: Error {
    case clearIncomplete
    case expired
}

@available(iOS 26, *)
final class TurnBackScheduler: IosReminderScheduler {
    private struct Metadata: AlarmMetadata {}
    private static let maximumSlots = 28
    @MainActor private static var operations: [String: Task<Void, Never>] = [:]
    @MainActor private static var generations: [String: Int] = [:]

    private let authorizeNotifications: () async throws -> Bool
    private let addNotification: (String, String, Date) async throws -> Void
    private let removeNotifications: ([String]) -> Void
    private let pendingNotificationIDs: () async -> [String]
    private let authorizeAlarms: () async throws -> Bool
    private let alarmAuthorizationState: () -> AlarmManager.AuthorizationState
    private let installAlarm: (UUID, String, Date) async throws -> Void
    private let cancelAlarm: (UUID) throws -> Void
    private let installedAlarmIDs: () throws -> [UUID]

    init(
        authorizeNotifications: (() async throws -> Bool)? = nil,
        addNotification: ((String, String, Date) async throws -> Void)? = nil,
        removeNotifications: (([String]) -> Void)? = nil,
        pendingNotificationIDs: (() async -> [String])? = nil,
        authorizeAlarms: (() async throws -> Bool)? = nil,
        alarmAuthorizationState: (() -> AlarmManager.AuthorizationState)? = nil,
        installAlarm: ((UUID, String, Date) async throws -> Void)? = nil,
        cancelAlarm: ((UUID) throws -> Void)? = nil,
        installedAlarmIDs: (() throws -> [UUID])? = nil
    ) {
        self.authorizeNotifications = authorizeNotifications ?? {
            try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
        }
        self.addNotification = addNotification ?? { id, title, date in
            let content = UNMutableNotificationContent()
            content.title = title
            content.sound = .default
            let trigger = UNTimeIntervalNotificationTrigger(
                timeInterval: max(0.1, date.timeIntervalSinceNow),
                repeats: false
            )
            try await UNUserNotificationCenter.current().add(
                UNNotificationRequest(identifier: id, content: content, trigger: trigger)
            )
        }
        self.removeNotifications = removeNotifications ?? {
            UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: $0)
        }
        self.pendingNotificationIDs = pendingNotificationIDs ?? {
            await UNUserNotificationCenter.current().pendingNotificationRequests().map(\.identifier)
        }
        self.authorizeAlarms = authorizeAlarms ?? {
            try await AlarmManager.shared.requestAuthorization() == .authorized
        }
        self.alarmAuthorizationState = alarmAuthorizationState ?? { AlarmManager.shared.authorizationState }
        self.installAlarm = installAlarm ?? Self.installNativeAlarm
        self.cancelAlarm = cancelAlarm ?? { try AlarmManager.shared.cancel(id: $0) }
        self.installedAlarmIDs = installedAlarmIDs ?? { try AlarmManager.shared.alarms.map(\.id) }
    }

    func replace(group: String, reminders: [IosReminder], useAlarm: Bool, completion: IosAlarmCompletion) {
        let enqueueOnMain = {
            MainActor.assumeIsolated {
                self.enqueueReplace(group: group, reminders: reminders, useAlarm: useAlarm, completion: completion)
            }
        }
        if Thread.isMainThread {
            enqueueOnMain()
        } else {
            DispatchQueue.main.async(execute: enqueueOnMain)
        }
    }

    @MainActor
    private func enqueueReplace(
        group: String,
        reminders: [IosReminder],
        useAlarm: Bool,
        completion: IosAlarmCompletion
    ) {
        let generation = (Self.generations[group] ?? 0) + 1
        Self.generations[group] = generation
        let previous = Self.operations[group]
        previous?.cancel()
        let operation = Task { @MainActor in
            await previous?.value
            let accepted = await replaceSerialized(
                group: group,
                reminders: reminders,
                useAlarm: useAlarm,
                generation: generation
            )
            completion.complete(scheduled: accepted)
        }
        Self.operations[group] = operation
    }

    @MainActor
    private func replaceSerialized(
        group: String,
        reminders: [IosReminder],
        useAlarm: Bool,
        generation: Int
    ) async -> Bool {
        do {
            try await clear(group: group)
            guard isCurrent(group: group, generation: generation) else { return false }
            if reminders.isEmpty { return true }
            guard reminders.count <= slots(in: group) else { return false }

            let authorized = useAlarm
                ? try await authorizeAlarms()
                : try await authorizeNotifications()
            guard isCurrent(group: group, generation: generation), !Task.isCancelled else { return false }
            guard authorized else { return false }

            let future = try validatedReminders(group: group, reminders: reminders)
            guard !future.isEmpty else { return false }
            return useAlarm
                ? await replaceAlarms(group: group, reminders: future, generation: generation)
                : await replaceNotifications(group: group, reminders: future, generation: generation)
        } catch {
            return false
        }
    }

    @MainActor
    private func validatedReminders(
        group: String,
        reminders: [IosReminder]
    ) throws -> [(UUID, String, Date, Int)] {
        let now = Date()
        return try reminders.enumerated().map { index, reminder in
            let date = Date(timeIntervalSince1970: Double(reminder.atMillis) / 1_000)
            guard date > now else { throw ReminderSchedulerError.expired }
            return (alarmIdentifier(group: group, slot: index), reminder.title, date, index)
        }
    }

    @MainActor
    private func replaceNotifications(
        group: String,
        reminders: [(UUID, String, Date, Int)],
        generation: Int
    ) async -> Bool {
        var inserted: [String] = []
        do {
            for reminder in reminders {
                guard isCurrent(group: group, generation: generation), !Task.isCancelled else {
                    throw CancellationError()
                }
                guard reminder.2 > Date() else { throw ReminderSchedulerError.expired }
                let id = notificationIdentifier(group: group, slot: reminder.3)
                try await addNotification(id, reminder.1, reminder.2)
                inserted.append(id)
                guard isCurrent(group: group, generation: generation), !Task.isCancelled else {
                    throw CancellationError()
                }
            }
            let pending = Set(await pendingNotificationIDs())
            guard isCurrent(group: group, generation: generation), !Task.isCancelled else {
                throw CancellationError()
            }
            guard inserted.allSatisfy(pending.contains) else { throw ReminderSchedulerError.clearIncomplete }
            return true
        } catch {
            removeNotifications(inserted)
            return false
        }
    }

    @MainActor
    private func replaceAlarms(
        group: String,
        reminders: [(UUID, String, Date, Int)],
        generation: Int
    ) async -> Bool {
        var inserted: [UUID] = []
        do {
            for reminder in reminders {
                guard isCurrent(group: group, generation: generation), !Task.isCancelled else {
                    throw CancellationError()
                }
                guard reminder.2 > Date() else { throw ReminderSchedulerError.expired }
                try await installAlarm(reminder.0, reminder.1, reminder.2)
                inserted.append(reminder.0)
                guard isCurrent(group: group, generation: generation), !Task.isCancelled else {
                    throw CancellationError()
                }
            }
            return true
        } catch {
            for id in inserted.reversed() {
                try? cancelAlarm(id)
            }
            return false
        }
    }

    @MainActor
    private func clear(group: String) async throws {
        try await clearNotifications(group: group)
        guard !Task.isCancelled else { throw CancellationError() }
        try clearAlarms(group: group)
    }

    @MainActor
    private func clearNotifications(group: String) async throws {
        let ids = (0..<slots(in: group)).map { notificationIdentifier(group: group, slot: $0) }
        removeNotifications(ids)
        let pending = Set(await pendingNotificationIDs())
        guard !Task.isCancelled else { throw CancellationError() }
        if ids.contains(where: pending.contains) {
            throw ReminderSchedulerError.clearIncomplete
        }
    }

    @MainActor
    private func clearAlarms(group: String) throws {
        // AlarmKit cannot query or cancel while unauthorized; in that state it also cannot contain new work for us.
        guard alarmAuthorizationState() == .authorized else { return }
        let owned = Set((0..<slots(in: group)).map { alarmIdentifier(group: group, slot: $0) })
        for id in try installedAlarmIDs() where owned.contains(id) {
            try cancelAlarm(id)
        }
        let remaining = try installedAlarmIDs()
        if remaining.contains(where: owned.contains) {
            throw ReminderSchedulerError.clearIncomplete
        }
    }

    @MainActor
    private func isCurrent(group: String, generation: Int) -> Bool {
        Self.generations[group] == generation
    }

    private func slots(in group: String) -> Int {
        switch group {
        case "turn-back": return 2
        case "water-boil": return 1
        default: return Self.maximumSlots
        }
    }

    private func notificationIdentifier(group: String, slot: Int) -> String {
        "\(group)-\(slot)"
    }

    private func alarmIdentifier(group: String, slot: Int) -> UUID {
        if group == "turn-back" {
            return UUID(uuidString: slot == 0
                ? "D1638220-B8A2-4120-8F52-29B7B007CD01"
                : "D1638220-B8A2-4120-8F52-29B7B007CD02")!
        }
        if group == "water-boil" {
            return UUID(uuidString: "D1638220-B8A2-4120-8F52-29B7B007CD03")!
        }

        var hash: UInt64 = 14695981039346656037
        for byte in Array("\(group)-\(slot)".utf8) {
            hash ^= UInt64(byte)
            hash &*= 1099511628211
        }
        return UUID(uuidString: String(format: "00000000-0000-4000-8000-%012llX", hash & 0xffffffffffff))!
    }

    private static func installNativeAlarm(id: UUID, title: String, date: Date) async throws {
        let attributes = AlarmAttributes(
            presentation: AlarmPresentation(alert: .init(
                title: LocalizedStringResource(stringLiteral: title),
                stopButton: .init(text: "Stop", textColor: .white, systemImageName: "stop.fill")
            )),
            metadata: Metadata(),
            tintColor: .orange
        )
        _ = try await AlarmManager.shared.schedule(
            id: id,
            configuration: .alarm(schedule: .fixed(date), attributes: attributes)
        )
    }
}
