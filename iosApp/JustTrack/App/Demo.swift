#if DEBUG
import Foundation
import Shared

/// Sample data for screenshots and trying the app in the simulator: launch with `-demo YES`, and
/// `-screen trips` (or bills, friends, analysis and so on) to open one screen, or `-screen tour` for the rest.
enum Demo {
    private static var on: Bool { UserDefaults.standard.bool(forKey: "demo") }
    static var screen: String { UserDefaults.standard.string(forKey: "screen") ?? "" }

    static func prepare(_ prefs: Prefs) {
        guard on else { return }
        prefs.monthlyBudget = 4_000_000
        prefs.monthlyIncome = 9_000_000
        prefs.quietDays = false
        prefs.billAlerts = false
        prefs.autoBackup = false
    }

    @MainActor
    static func run(_ app: AppModel) async {
        if UserDefaults.standard.bool(forKey: "selfcheck") { await SelfCheck.run(app) }
        guard on else { return }
        if app.tracker.monthlyBudgets().isEmpty {
            while !app.ready { try? await Task.sleep(for: .milliseconds(50)) }
            await app.run { try await seed(app.tracker, app.data) }
        }
        switch screen {
        case "entries": app.tab = .entries
        case "analysis": app.tab = .analysis
        case "friends": app.tab = .friends
        case "", "home": app.tab = .home
        case "more": app.tab = .more
        case "tour": await DemoTour.run(app)
        case "entry": app.entry = EntryRequest(amountMinor: 45_000, note: "Dinner")
        default:
            app.place = Place(rawValue: screen)
            app.tab = .more
        }
    }

    @MainActor
    private static func seed(_ tracker: Tracker, _ data: LedgerSnapshot) async throws {
        let today = Dates.shared.today()
        let bank = data.accounts[0].id
        func id(_ name: String) -> Int64 { data.categories.first { $0.name == name }?.id ?? 0 }

        func add(_ name: String, _ minor: Int64, _ category: String, _ daysAgo: Int64, type: TransactionType = .expense, trip: String = "", with: [String] = []) async throws {
            let split = Splits.shared.plan(totalMinor: minor, people: with, payer: "", mode: .equal, custom: [], mineMinor: 0, inTrip: !trip.isEmpty)
            _ = try await tracker.saveEntry(
                existingId: 0, accountId: bank, categoryId: id(category), type: type, transferAccountId: 0,
                amountMinor: minor, currency: "INR", dateEpochDay: today - daysAgo, note: name, tripName: trip,
                excludeFromBudget: !trip.isEmpty, splitWith: split.splitWith, owedMinor: split.owedMinor,
                splitShares: split.shares, paidBy: ""
            )
        }

        for month in Int64(0)..<6 {
            let back = month * 30
            try await add("Salary", 9_000_000, "Salary", back + 8, type: .income)
            try await add("Rent", 1_500_000, "House", back + 7)
            try await add("Metro card", 50_000, "Transport", back + 5)
            try await add("Groceries", 185_000 + month * 9_000, "Food", back + 4)
            try await add("Lunch", 24_000, "Eating out", back + 2)
            try await add("Petrol", 120_000, "Petrol", back + 3)
            try await add("Movie night", 78_000, "Entertainment", back + 6, with: ["Asha", "Ravi"])
        }
        try await add("Coffee", 18_000, "Eating out", 0)
        try await add("Beach shack dinner", 420_000, "Eating out", 12, trip: "Goa", with: ["Asha", "Ravi"])
        try await add("Scooter hire", 160_000, "Transport", 13, trip: "Goa", with: ["Asha"])
        try await add("Hotel", 900_000, "Trip", 14, trip: "Goa", with: ["Asha", "Ravi"])

        _ = try await tracker.addFriendEntry(person: "Meera", amountMinor: 65_000, currency: "INR", theyOweMe: false, note: "Concert tickets", dateEpochDay: today - 1, accountId: bank)
        _ = try await tracker.saveBill(id: 0, name: "Netflix", subscription: true, amountMinor: 64_900, currency: "INR", categoryId: id("Entertainment"), accountId: bank, cycle: .monthly, nextDueEpochDay: today + 3, reminderDaysBefore: 2, active: true, notes: "")
        _ = try await tracker.saveBill(id: 0, name: "Wi-Fi", subscription: false, amountMinor: 99_900, currency: "INR", categoryId: id("Bills"), accountId: bank, cycle: .monthly, nextDueEpochDay: today - 1, reminderDaysBefore: 2, active: true, notes: "")
        try await tracker.saveWish(id: 0, title: "Noise-cancelling headphones", storeName: "Amazon", url: "https://www.amazon.in/dp/example", priceMinor: 1_899_000, currency: "INR", status: .waiting, coolDownDays: 1, createdAtEpochDay: today - 2, notes: "")
        try await tracker.saveInvestment(id: 0, name: "Index fund", kind: .mutualFund, investedMinor: 5_000_000, currentValueMinor: 5_640_000, currency: "INR", dateEpochDay: today - 200, notes: "")
        try await tracker.saveInvestment(id: 0, name: "Tech shares", kind: .stock, investedMinor: 1_200_000, currentValueMinor: 1_105_000, currency: "INR", dateEpochDay: today - 90, notes: "")
        _ = try await tracker.createGiftPool(name: "Ravi's birthday", totalMinor: 300_000, currency: "INR", friends: ["Asha", "Meera"], includeMe: true, accountId: bank)
        tracker.setMonthlyBudget(categoryId: id("Food"), amountMinor: 300_000)
        tracker.setMonthlyBudget(categoryId: id("Transport"), amountMinor: 100_000)
    }
}
#endif
