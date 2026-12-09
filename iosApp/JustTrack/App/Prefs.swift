import Shared
import SwiftUI

/// Settings kept on this iPhone. Names follow Android's preference keys.
final class Prefs: ObservableObject {
    @AppStorage("theme_style") var theme = "JUST_TRACK_CORE"
    @AppStorage("appearance_mode") var appearance = Appearance.system.rawValue
    @AppStorage("default_currency") var currency = "INR"
    @AppStorage("main_layout_style") var homeLayout = HomeLayout.ring.rawValue
    @AppStorage("home_backdrop_style") var backdrop = true
    @AppStorage("animations_enabled") var animations = true
    @AppStorage("haptics_enabled") var haptics = true
    @AppStorage("default_period") var defaultPeriod = "MONTH"
    @AppStorage("default_ledger_by_day") var ledgerByDay = false
    @AppStorage("smart_note_auto_category") var suggestCategory = true
    @AppStorage("week_starts_sunday") var weekStartsSunday = false
    @AppStorage("keypad_calculator") var calculatorKeypad = false
    @AppStorage("show_month_strip") var showMonthStrip = true

    @AppStorage("privacy_blur") var hideAmounts = false
    @AppStorage("biometric_lock") var appLock = false

    @AppStorage("monthly_budget_minor") var monthlyBudget = 0
    @AppStorage("monthly_income_minor") var monthlyIncome = 0
    @AppStorage("monthly_work_hours") var workHours = 160
    @AppStorage("exclude_outliers_avg") var leaveOutFixed = true

    @AppStorage("multi_account_transfer") var multiAccount = false
    @AppStorage("subscriptions_recurring") var billsEnabled = true
    @AppStorage("subscription_alerts") var billAlerts = true
    @AppStorage("active_trip_tag") var activeTrip = ""

    @AppStorage("reminder_enabled") var reminderOn = false
    @AppStorage("reminder_times") var reminderTimes = "21:00"
    @AppStorage("quiet_days_enabled") var quietDays = true

    @AppStorage("auto_backup_enabled") var autoBackup = true
    @AppStorage("last_auto_backup_day") var lastAutoBackupDay = 0

    @AppStorage("pay_enabled") var payRequests = false
    @AppStorage("pay_service") var payService = ""
    @AppStorage("pay_handle") var payHandle = ""
    @AppStorage("self_name") var selfName = ""

    @AppStorage("widget_hide_amounts") var widgetHideAmounts = false

    var weekStartsMonday: Bool { !weekStartsSunday }

    /// A price as working time, or an empty string when the income isn't set.
    func workTime(_ minor: Int64) -> String {
        Texts.shared.workHours(amountMinor: minor, monthlyIncomeMinor: Int64(monthlyIncome), monthlyHours: Int32(workHours))
    }

    func friendPayTo(_ name: String) -> String {
        UserDefaults.standard.string(forKey: Self.friendKey(name)) ?? ""
    }

    func setFriendPayTo(_ name: String, _ value: String) {
        UserDefaults.standard.set(value.trimmingCharacters(in: .whitespaces), forKey: Self.friendKey(name))
    }

    private static func friendKey(_ name: String) -> String {
        "friend_pay:" + name.trimmingCharacters(in: .whitespaces).lowercased()
    }

    /// Daily reminder times as hour and minute, in order.
    var reminderClock: [DateComponents] {
        reminderTimes.split(separator: ",").compactMap { part in
            let bits = part.split(separator: ":").compactMap { Int($0) }
            guard bits.count == 2, (0...23).contains(bits[0]), (0...59).contains(bits[1]) else { return nil }
            return DateComponents(hour: bits[0], minute: bits[1])
        }
        .sorted { ($0.hour ?? 0, $0.minute ?? 0) < ($1.hour ?? 0, $1.minute ?? 0) }
    }

    func setReminderClock(_ times: [DateComponents]) {
        let texts = Set(times.map { String(format: "%02d:%02d", $0.hour ?? 21, $0.minute ?? 0) })
        reminderTimes = texts.sorted().joined(separator: ",")
    }
}

enum HomeLayout: String, CaseIterable, Identifiable {
    case ring = "DONUT_RING", bars = "CATEGORY_BARS", timeline = "DAILY_TIMELINE"
    var id: String { rawValue }
    var label: String {
        switch self {
        case .ring: "Ring"
        case .bars: "Category bars"
        case .timeline: "Daily timeline"
        }
    }
}

/// Lets the shared Kotlin code keep its small settings in UserDefaults.
final class DefaultsStore: NSObject, KeyValueStore {
    func getString(key: String) -> String? { UserDefaults.standard.string(forKey: key) }

    func putString(key: String, value: String?) {
        if let value {
            UserDefaults.standard.set(value, forKey: key)
        } else {
            UserDefaults.standard.removeObject(forKey: key)
        }
    }
}
