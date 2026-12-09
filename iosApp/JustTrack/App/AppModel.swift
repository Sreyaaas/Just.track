import Shared
import SwiftUI
import WidgetKit

/// What the entry sheet should open with.
struct EntryRequest: Identifiable {
    let id = UUID()
    var type: TransactionType = .expense
    var categoryId: Int64 = 0
    var editing: TransactionDetailRow?
    var amountMinor: Int64 = 0
    var note = ""
    var accountId: Int64 = 0
    var tripName = ""
    /// Saving pays this bill and moves it to its next due date.
    var bill: RecurringBillEntity?
    /// Saving marks this wish as bought.
    var wish: WishlistItemEntity?
}

/// A short line shown at the bottom of the screen, with Undo when the action can be reverted.
struct Notice: Equatable {
    let id = UUID()
    let text: String
    var undoId: Int64 = 0
}

struct IncomingTrip: Identifiable {
    let id = UUID()
    let text: String
    let plan: TripImportPlan
}

struct IncomingBackup: Identifiable {
    let id = UUID()
    let text: String
}

struct CatchUpRequest: Identifiable {
    let id = UUID()
    let plan: CatchUpPlan
}

enum AppTab: Hashable { case home, entries, analysis, friends, more }

@MainActor
final class AppModel: ObservableObject {
    let tracker: Tracker
    let prefs: Prefs

    @Published private(set) var data = LedgerSnapshot.companion.EMPTY
    @Published private(set) var ready = false
    @Published private(set) var today = Dates.shared.today()
    @Published var notice: Notice?
    @Published var problem: String?

    @Published var tab = AppTab.home
    /// A screen inside More to open next.
    @Published var place: Place?
    @Published var deleting: TransactionDetailRow?
    @Published var entry: EntryRequest?
    @Published var catchUp: CatchUpRequest?
    @Published var incomingTrip: IncomingTrip?
    @Published var incomingBackup: IncomingBackup?
    @Published var newWish: WishDraft?

    private var watcher: Watcher?
    private var alerts: Task<Void, Never>?
    /// Links opened before the entries were loaded.
    private var waiting: [URL] = []

    init(prefs: Prefs) {
        self.prefs = prefs
        BackupCrypto.shared.cipher = AppleBackupCipher()
        tracker = IosStoreKt.sharedTracker(settings: DefaultsStore())
    }

    // MARK: Loading

    func start() async {
        guard watcher == nil else { return }
        do {
            let added = try await tracker.start().intValue
            if added > 0 { say(added == 1 ? "Added 1 monthly entry" : "Added \(added) monthly entries") }
        } catch {
            problem = error.localizedDescription
        }
        watch()
    }

    private func watch() {
        watcher?.close()
        watcher = tracker.watch { [weak self] snapshot in
            Task { @MainActor in self?.apply(snapshot) }
        }
    }

    private func apply(_ snapshot: LedgerSnapshot) {
        data = snapshot
        ready = true
        WidgetFeed.write(snapshot, prefs: prefs)
        // One at a time, so an older snapshot can't put back an alert a newer one removed.
        let previous = alerts
        alerts = Task {
            await previous?.value
            await Alerts.refresh(snapshot: data, prefs: prefs, tracker: tracker)
        }
        let links = waiting
        waiting = []
        links.forEach(open)
    }

    /// Re-reads what depends on the clock. Called whenever the app comes to the front.
    func becameActive() async {
        guard ready else { return }
        let now = Dates.shared.today()
        if now != today {
            today = now
            _ = try? await tracker.start()
            watch()
        }
        await AutoBackup.runIfDue(tracker: tracker, prefs: prefs)
    }

    /// Reminders and widgets also depend on settings, not just on entries.
    func settingsChanged() {
        apply(data)
    }

    // MARK: Writing

    func say(_ text: String, undoId: Int64 = 0) {
        notice = Notice(text: text, undoId: undoId)
    }

    /// Runs a write and reports a failure. Returns true when it worked.
    @discardableResult
    func run(_ success: String? = nil, _ work: () async throws -> Void) async -> Bool {
        do {
            try await work()
            if let success { say(success) }
            return true
        } catch is CancellationError {
            return false
        } catch {
            problem = error.localizedDescription
            return false
        }
    }

    func act(_ success: String? = nil, _ work: @escaping () async throws -> Void) {
        Task { await run(success, work) }
    }

    func undo(_ id: Int64) {
        act { [self] in say(try await tracker.undo(entryId: id)) }
    }

    func delete(_ row: TransactionDetailRow) {
        act("Entry deleted") { [self] in try await tracker.deleteEntry(id: row.id) }
    }

    func edit(_ row: TransactionDetailRow) {
        entry = EntryRequest(type: row.type, editing: row)
    }

    func pay(_ bill: RecurringBillEntity) {
        entry = EntryRequest(
            type: .expense, categoryId: bill.categoryId?.int64Value ?? 0, amountMinor: bill.amountMinor,
            note: bill.name, accountId: bill.accountId, bill: bill
        )
    }

    func skip(_ bill: RecurringBillEntity) {
        act { [self] in
            if let done = try await tracker.skipBill(billId: bill.id, todayEpochDay: today) {
                say(done.message, undoId: done.undoId)
            }
        }
    }

    func openCatchUp() {
        act { [self] in
            let last = try await tracker.latestLoggedMillis().int64Value
            catchUp = CatchUpRequest(plan: MonthView.shared.catchUp(snapshot: data, lastLoggedMillis: last))
        }
    }

    // MARK: Showing amounts

    /// Entries logged in other currencies show their own; totals use the first account's.

    func money(_ minor: Int64, _ currency: String? = nil, plus: Bool = false) -> String {
        let code = currency ?? self.currency
        return plus
            ? Money.shared.signed(minor: minor, currency: code, masked: prefs.hideAmounts)
            : Money.shared.format(minor: minor, currency: code, masked: prefs.hideAmounts)
    }

    var currency: String { data.accounts.first?.currency ?? prefs.currency }

    var mainAccountId: Int64 { data.accounts.first?.id ?? 1 }

    // MARK: Links and files

    /// justtrack://entry, justtrack://catchup, justtrack://wishlist, and trip or backup files.
    func open(_ url: URL) {
        guard ready else {
            waiting.append(url)
            return
        }
        if url.isFileURL {
            openFile(url)
            return
        }
        guard url.scheme == "justtrack" else { return }
        let query = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        func value(_ name: String) -> String? { query.first { $0.name == name }?.value }
        switch url.host() {
        case "entry":
            let type: TransactionType = value("type") == "INCOME" ? .income : .expense
            entry = EntryRequest(type: type, categoryId: Int64(value("categoryId") ?? "") ?? 0)
        case "catchup":
            openCatchUp()
        case "wishlist":
            newWish = WishDraft(shared: value("text") ?? "")
        case "bills":
            place = .bills
            tab = .more
        case "friends":
            tab = .friends
        default:
            tab = .home
        }
    }

    func openFile(_ url: URL) {
        do {
            openText(try FileReading.text(at: url))
        } catch {
            problem = error.localizedDescription
        }
    }

    /// Shows the trip preview for a shared trip, or asks before restoring a backup.
    func openText(_ text: String) {
        act { [self] in
            if let plan = try await tracker.planTripImport(fileText: text, me: prefs.selfName) {
                incomingTrip = IncomingTrip(text: text, plan: plan)
            } else {
                incomingBackup = IncomingBackup(text: text)
            }
        }
    }
}

enum FileReading {
    struct TooLarge: LocalizedError {
        var errorDescription: String? { "That file is too large" }
    }

    struct NotText: LocalizedError {
        var errorDescription: String? { "That file isn't a just.track file" }
    }

    static func text(at url: URL) throws -> String {
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        let size = try url.resourceValues(forKeys: [.fileSizeKey]).fileSize ?? 0
        guard size <= 100 * 1024 * 1024 else { throw TooLarge() }
        guard let text = String(data: try Data(contentsOf: url), encoding: .utf8) else { throw NotText() }
        return text
    }
}

extension Int64 {
    /// For Kotlin parameters that may be empty.
    var boxed: KotlinLong { KotlinLong(value: self) }
}

extension TransactionDetailRow: Identifiable {
    /// The note, or the category when there isn't one.
    var title: String {
        let note = description_.trimmingCharacters(in: .whitespaces)
        if !note.isEmpty { return note }
        if type == .transfer { return "Transfer" }
        return categoryName ?? "Entry"
    }
}

extension CategoryEntity: Identifiable {}
extension AccountEntity: Identifiable {}
extension RecurringBillEntity: Identifiable {}
extension WishlistItemEntity: Identifiable {}
extension InvestmentEntity: Identifiable {}
extension DayGroup: Identifiable { public var id: Int64 { epochDay } }
extension SettleUpPerson: Identifiable { public var id: String { personName } }
extension TripSummary: Identifiable { public var id: String { tripName } }
extension UndoEntry: Identifiable {}
