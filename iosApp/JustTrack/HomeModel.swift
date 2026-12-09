import Foundation
import Shared

struct Entry: Identifiable, Equatable {
    let id: Int64
    let title: String
    let category: String
    let amountMinor: Int64
    let currency: String
    let isExpense: Bool
}

@MainActor
final class HomeModel: ObservableObject {
    @Published private(set) var entries: [Entry] = []
    @Published private(set) var spentMinor: Int64 = 0
    @Published private(set) var currency = "INR"
    @Published private(set) var categories: [CategoryEntity] = []
    @Published var errorMessage: String?

    private let store = IosStoreKt.sharedStore()
    private var watcher: Watcher?

    func start() async {
        guard watcher == nil else { return }
        do {
            try await store.ensureStarterData()
            categories = try await store.expenseCategories()
        } catch {
            errorMessage = error.localizedDescription
        }
        watcher = store.watchRecent(limit: 50) { [weak self] rows in
            Task { @MainActor in
                self?.entries = rows.map(Entry.init(row:))
                await self?.refreshSummary()
            }
        }
    }

    func refreshSummary() async {
        do {
            let summary = try await store.monthSummary()
            spentMinor = summary.spentMinor
            currency = summary.currency
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func addExpense(amountMinor: Int64, categoryId: Int64?, note: String) async -> Bool {
        do {
            _ = try await store.addExpense(
                amountMinor: amountMinor,
                categoryId: categoryId.map { KotlinLong(value: $0) },
                note: note
            )
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func delete(_ entry: Entry) async {
        do {
            try await store.delete(transactionId: entry.id)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    deinit {
        watcher?.close()
    }
}

private extension Entry {
    init(row: TransactionDetailRow) {
        let note = row.description_.trimmingCharacters(in: .whitespaces)
        self.init(
            id: row.id,
            title: note.isEmpty ? (row.categoryName ?? "Entry") : note,
            category: row.categoryName ?? "",
            amountMinor: row.amountMinor,
            currency: row.currency,
            isExpense: row.type == .expense
        )
    }
}
