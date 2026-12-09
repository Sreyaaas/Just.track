import Foundation
import Shared
import UserNotifications

/// Local notifications: daily reminders, bills, quiet days and settle-up reminders. iOS keeps at
/// most 64 waiting, so bills are limited to the next ones due.
enum Alerts {
    private static var center: UNUserNotificationCenter { .current() }
    private static let settleKey = "settle_reminders"

    static func allow() async -> Bool {
        (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    static func denied() async -> Bool {
        await center.notificationSettings().authorizationStatus == .denied
    }

    /// Replaces everything the app schedules for itself. Settle-up reminders are left alone.
    @MainActor
    static func refresh(snapshot: LedgerSnapshot, prefs: Prefs, tracker: Tracker) async {
        let mine = await center.pendingNotificationRequests().map(\.identifier).filter { !$0.hasPrefix("settle:") }
        center.removePendingNotificationRequests(withIdentifiers: mine)

        let times = prefs.reminderClock
        if prefs.reminderOn {
            for time in times {
                await add(
                    "daily:\(time.hour ?? 0):\(time.minute ?? 0)",
                    title: "Did you track your spends today?",
                    body: "Take 10 seconds to log today's expenses.",
                    link: "justtrack://entry?type=EXPENSE",
                    trigger: UNCalendarNotificationTrigger(dateMatching: time, repeats: true)
                )
            }
        }

        if prefs.billsEnabled && prefs.billAlerts {
            let clock = times.first ?? DateComponents(hour: 21, minute: 0)
            for bill in snapshot.bills.filter(\.isActive).sorted(by: { $0.nextDueEpochDay < $1.nextDueEpochDay }).prefix(20) {
                await schedule(bill: bill, clock: clock, currencyHidden: prefs.hideAmounts)
            }
        }

        let last = (try? await tracker.latestLoggedMillis().int64Value) ?? 0
        if prefs.quietDays, last > 0 {
            let quiet = Calendar.current.date(byAdding: .day, value: 3, to: Date(timeIntervalSince1970: Double(last) / 1000)) ?? Date()
            if let at = Calendar.current.date(bySettingHour: 20, minute: 30, second: 0, of: quiet), at > Date() {
                await add(
                    "quiet", title: "3 days blank", body: "Nothing spent, or forgot? Catch up in a few taps.",
                    link: "justtrack://catchup", trigger: once(at)
                )
            }
        }
    }

    private static func schedule(bill: RecurringBillEntity, clock: DateComponents, currencyHidden: Bool) async {
        let amount = Money.shared.format(minor: bill.amountMinor, currency: bill.currency, masked: currencyHidden)
        let early = Int64(max(0, bill.reminderDaysBefore))
        for (day, text) in Set([early, 0]).map({ ($0, $0 == 0 ? "due today" : $0 == 1 ? "due tomorrow" : "due in \($0) days") }) {
            guard let at = date(epochDay: bill.nextDueEpochDay - day, clock: clock), at > Date() else { continue }
            await add("bill:\(bill.id):\(day)", title: bill.name, body: "\(amount), \(text)", link: "justtrack://bills", trigger: once(at))
        }
    }

    // MARK: Settle-up

    static func settleTimes() -> [String: Date] {
        let saved = UserDefaults.standard.dictionary(forKey: settleKey) as? [String: Double] ?? [:]
        return saved.mapValues { Date(timeIntervalSince1970: $0) }.filter { $0.value > Date() }
    }

    static func setSettle(_ person: String, at date: Date?) async {
        center.removePendingNotificationRequests(withIdentifiers: ["settle:" + person])
        var all = settleTimes().mapValues(\.timeIntervalSince1970)
        all[person] = date?.timeIntervalSince1970
        UserDefaults.standard.set(all, forKey: settleKey)
        guard let date else { return }
        await add(
            "settle:" + person, title: "Settle up with \(person)",
            body: "You asked to be reminded. Open Friends to see what's left.", link: "justtrack://friends", trigger: once(date)
        )
    }

    // MARK: Helpers

    private static func once(_ date: Date) -> UNNotificationTrigger {
        let parts = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: date)
        return UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
    }

    private static func date(epochDay: Int64, clock: DateComponents) -> Date? {
        Calendar.current.date(bySettingHour: clock.hour ?? 21, minute: clock.minute ?? 0, second: 0, of: Date(epochDay: epochDay))
    }

    private static func add(_ id: String, title: String, body: String, link: String, trigger: UNNotificationTrigger) async {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        content.userInfo = ["link": link]
        try? await center.add(UNNotificationRequest(identifier: id, content: content, trigger: trigger))
    }
}

/// Opens the right screen when a notification is tapped, and shows alerts while the app is open.
final class NotificationTaps: NSObject, UNUserNotificationCenterDelegate {
    /// A notification can launch the app before the first screen sets `open`.
    @MainActor private var pending: URL?
    @MainActor var open: ((URL) -> Void)? {
        didSet {
            if let pending { open?(pending) }
            pending = nil
        }
    }

    @MainActor private func go(_ url: URL) {
        if let open { open(url) } else { pending = url }
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        guard let text = response.notification.request.content.userInfo["link"] as? String, let url = URL(string: text) else { return }
        await go(url)
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .sound]
    }
}

extension Date {
    /// Midday on the phone's calendar, so a day never shifts with the time zone.
    init(epochDay: Int64) {
        let day = Dates.shared
        let parts = DateComponents(
            year: Int(day.year(day: epochDay)), month: Int(day.month(day: epochDay)), day: Int(day.dayOfMonth(day: epochDay)), hour: 12
        )
        self = Calendar(identifier: .gregorian).date(from: parts) ?? Date()
    }

    var epochDay: Int64 {
        let parts = Calendar(identifier: .gregorian).dateComponents([.year, .month, .day], from: self)
        return Dates.shared.of(year: Int32(parts.year ?? 1970), month: Int32(parts.month ?? 1), dayOfMonth: Int32(parts.day ?? 1))
    }
}
