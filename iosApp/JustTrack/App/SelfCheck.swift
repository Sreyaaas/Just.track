#if DEBUG
import Foundation
import Shared
import UIKit

/// Runs the real database, backup and split code on a simulator. CI starts the app with
/// `-selfcheck YES` and reads the printed lines. It erases the simulator's data.
@MainActor
enum SelfCheck {
    private static var failures = 0

    private static func check(_ name: String, _ passed: Bool) {
        print(passed ? "CHECK ok: \(name)" : "CHECK FAILED: \(name)")
        if !passed { failures += 1 }
    }

    static func run(_ app: AppModel) async {
        setvbuf(stdout, nil, _IOLBF, 0)
        while !app.ready { try? await Task.sleep(for: .milliseconds(50)) }
        looks()
        numbers()
        crypto()
        do {
            try await ledger(app)
            try await backups(app)
            try await moneyActions(app)
        } catch {
            check("no unexpected error: \(error.localizedDescription)", false)
        }
        print("SELFCHECK DONE failures=\(failures)")
        fflush(stdout)
        exit(failures == 0 ? 0 : 1)
    }

    private static func looks() {
        let missing = Set(CategoryIcons.options.map(\.symbol)).filter { UIImage(systemName: $0) == nil }
        check("every category icon exists \(missing.sorted())", missing.isEmpty)
        check("15 themes", ThemeStyle.all.count == 15)
    }

    private static func numbers() {
        check("1,250.50 reads as 125050", Amount.minor("1,250.50", decimalSeparator: ".") == 125_050)
        check("1.250,50 reads as 125050 with a decimal comma", Amount.minor("1.250,50", decimalSeparator: ",") == 125_050)
        check("120+45 adds up", Amount.minor("120+45", decimalSeparator: ".") == 16_500)
        check("amounts go back to text", Amount.text(125_050, decimalSeparator: ",") == "1250,5")
        let today = Dates.shared.today()
        let wrong = (today - 400...today + 400).filter { Date(epochDay: $0).epochDay != $0 }
        check("dates survive the date picker", wrong.isEmpty)
    }

    /// Made by the Android code with the password "pass 1234".
    private static let fromAndroid = """
    {"format":"just.track encrypted backup","version":1,"kdf":"PBKDF2WithHmacSHA256","iterations":210000,\
    "salt":"eJuf4RdYZaCSw+YzI8N8jw==","iv":"MosFw0djfPc/Awaa","data":"lXsNenQz4feL9eY/NBZmehXwXF7orzpEfrHPc88/WihW7D+YhQ=="}
    """

    private static func crypto() {
        check("opens a backup locked on Android", BackupCrypto.shared.decrypt(text: fromAndroid, password: "pass 1234") == "{\"note\":\"Chai ₹20\"}")
        check("keychain keeps the backup password", BackupPassword.save("check 123") && BackupPassword.read() == "check 123")
        BackupPassword.save(nil)
        check("keychain forgets the backup password", BackupPassword.read() == nil)
    }

    private static func waitFor(_ app: AppModel, _ done: (LedgerSnapshot) -> Bool) async -> Bool {
        for _ in 0..<100 {
            if done(app.data) { return true }
            try? await Task.sleep(for: .milliseconds(50))
        }
        return false
    }

    private static func add(_ app: AppModel, _ note: String, _ minor: Int64, people: [String] = [], trip: String = "") async throws -> Int64 {
        let plan = Splits.shared.plan(totalMinor: minor, people: people, payer: "", mode: .equal, custom: [], mineMinor: 0, inTrip: !trip.isEmpty)
        return try await app.tracker.saveEntry(
            existingId: 0, accountId: app.mainAccountId, categoryId: app.data.activeCategories(income: false)[0].id, type: .expense,
            transferAccountId: 0, amountMinor: minor, currency: "INR", dateEpochDay: app.today, note: note, tripName: trip,
            excludeFromBudget: !trip.isEmpty, splitWith: plan.splitWith, owedMinor: plan.owedMinor, splitShares: plan.shares, paidBy: ""
        ).int64Value
    }

    private static func ledger(_ app: AppModel) async throws {
        check("starts with an account and categories", !app.data.accounts.isEmpty && app.data.categories.count > 10)
        let id = try await add(app, "Self check tea", 12_345)
        check("a saved entry shows up", await waitFor(app) { $0.transaction(id: id)?.amountMinor == 12_345 })
        check("the note suggests its category", try await app.tracker.suggestCategory(type: .expense, note: "Self check tea").int64Value != 0)
        check("search finds it", Screens.shared.search(snapshot: app.data, query: "check tea").contains { $0.id == id })
        check("bad input gives an error, not a crash", await throwsError { _ = try await add(app, "Nothing", 0) })
        try await app.tracker.deleteEntry(id: id)
        check("a deleted entry goes away", await waitFor(app) { $0.transaction(id: id) == nil })
    }

    private static func backups(_ app: AppModel) async throws {
        _ = try await add(app, "Backup one", 5_000)
        _ = try await add(app, "Backup two ₹", 7_500, people: ["Asha"])
        _ = await waitFor(app) { $0.transactions.contains { $0.description_ == "Backup two ₹" } }
        let before = app.data.transactions.map { "\($0.description_)|\($0.amountMinor)|\($0.tripSplitShares ?? "")" }.sorted()
        let food = app.data.activeCategories(income: false)[0]
        app.tracker.setMonthlyBudget(categoryId: food.id, amountMinor: 90_000)

        let plain = try await app.tracker.exportBackup(password: "")
        let locked = try await app.tracker.exportBackup(password: "secret 1")
        check("a locked backup hides the notes", app.tracker.isEncryptedBackup(text: locked) && !locked.contains("Backup one"))
        check("the wrong password is refused", await throwsError { _ = try await app.tracker.restoreBackup(text: locked, password: "secret 2") })
        check("a broken file is refused", await throwsError { _ = try await app.tracker.restoreBackup(text: "{}", password: "") })
        check("a failed restore changes nothing", app.data.transactions.count == before.count)

        _ = try await add(app, "Added after the backup", 100)
        for (name, text, password) in [("plain", plain, ""), ("locked", locked, "secret 1")] {
            let count = try await app.tracker.restoreBackup(text: text, password: password).intValue
            let same = await waitFor(app) { data in
                data.transactions.map { "\($0.description_)|\($0.amountMinor)|\($0.tripSplitShares ?? "")" }.sorted() == before
            }
            check("a \(name) backup comes back whole", count == before.count && same)
        }
        check("category budgets survive a restore", await waitFor(app) { data in
            let newFood = data.categories.first { $0.name == food.name && $0.type == food.type }
            return app.tracker.monthlyBudgets().amountMinor(categoryId: newFood?.id ?? 0) == 90_000
        })
        var fields = try JSONSerialization.jsonObject(with: Data(plain.utf8)) as? [String: Any] ?? [:]
        fields["savedChats"] = [["title": "Trip plan", "url": "https://claude.ai/chat/1", "createdAtMillis": 1_700_000_000_000]]
        let fromAndroid = String(decoding: try JSONSerialization.data(withJSONObject: fields), as: UTF8.self)
        _ = try await app.tracker.restoreBackup(text: fromAndroid, password: "")
        check("chats saved on Android stay in the backup", try await app.tracker.exportBackup(password: "").contains("Trip plan"))
        _ = await waitFor(app) { $0.transactions.count == before.count }

        let file = try await AutoBackup.run(tracker: app.tracker, prefs: app.prefs)
        check("automatic backups are written", FileManager.default.fileExists(atPath: file.path()))
    }

    private static func moneyActions(_ app: AppModel) async throws {
        let shared = try await add(app, "Self check dinner", 9_000, people: ["Ravi", "Meera"])
        _ = await waitFor(app) { $0.transaction(id: shared) != nil }
        check("an equal split owes a third", Splits.shared.leftFor(row: app.data.transaction(id: shared)!, person: "Ravi") == 3_000)
        let settled = try await app.tracker.settleFriend(person: "Ravi", amountMinor: 3_000, currency: "INR", entryId: shared)
        check("paying back lowers what you spent", await waitFor(app) { $0.transaction(id: shared)?.amountMinor == 6_000 })
        _ = try await app.tracker.undo(entryId: settled?.undoId ?? 0)
        check("undo puts it back", await waitFor(app) { $0.transaction(id: shared)?.amountMinor == 9_000 })

        let due = app.today
        let bill = try await app.tracker.saveBill(
            id: 0, name: "Self check bill", subscription: true, amountMinor: 19_900, currency: "INR", categoryId: 0, accountId: app.mainAccountId,
            cycle: .monthly, nextDueEpochDay: due, reminderDaysBefore: 2, active: true, notes: ""
        ).int64Value
        let paid = try await app.tracker.payBill(billId: bill, accountId: app.mainAccountId, amountMinor: 19_900, dateEpochDay: due)
        check("paying a bill moves it on", await waitFor(app) { $0.bills.first { $0.id == bill }?.nextDueEpochDay ?? 0 > due })
        _ = try await app.tracker.undo(entryId: paid?.undoId ?? 0)
        check("undoing a payment moves it back", await waitFor(app) { $0.bills.first { $0.id == bill }?.nextDueEpochDay == due })

        _ = try await add(app, "Self check hotel", 40_000, people: ["Asha"], trip: "Check trip")
        check("an entry makes its trip", await waitFor(app) { $0.trip(name: "Check trip")?.transactions.count == 1 })
        let file = try await app.tracker.exportTrip(tripName: "Check trip", senderName: "Sam") ?? ""
        let plan = try await app.tracker.planTripImport(fileText: file, me: "Asha")
        check("a trip file can be read back", plan?.tripName == "Check trip" && plan?.items.count == 1)
        check("a backup isn't taken for a trip", try await app.tracker.planTripImport(fileText: app.tracker.exportBackup(password: ""), me: "") == nil)

        let widget = WidgetFeed.make(app.data, hidden: false, fallbackCurrency: "INR")
        check("the widget has amounts and buttons", !widget.spentToday.isEmpty && !widget.buttons.isEmpty)
        print("INFO app group available: \(WidgetData.read() != nil)")
    }

    private static func throwsError(_ work: () async throws -> Void) async -> Bool {
        do {
            try await work()
            return false
        } catch {
            return true
        }
    }
}
#endif
