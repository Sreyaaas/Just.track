import Shared
import SwiftUI

// MARK: Accounts

struct AccountsView: View {
    @EnvironmentObject private var app: AppModel
    @State private var editing: Draft?

    struct Draft: Identifiable {
        let id = UUID()
        var account: AccountEntity?
    }

    var body: some View {
        ThemedList {
            Section {
                ForEach(app.data.balances, id: \.accountId) { row in
                    Button { editing = Draft(account: app.data.account(id: row.accountId)) } label: {
                        HStack(spacing: 12) {
                            CategoryBadge(iconKey: row.iconKey, color: row.colorHex)
                            Text(row.name)
                            Spacer()
                            Text(app.money(row.currentBalanceMinor, row.currency)).monospacedDigit()
                                .foregroundStyle(row.currentBalanceMinor < 0 ? Color.spent : .primary)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            } footer: {
                Text("Balances count entries up to today.")
            }
        }
        .navigationTitle("Accounts")
        .toolbar { Button { editing = Draft() } label: { Label("Add account", systemImage: "plus") } }
        .sheet(item: $editing) { AccountEditor(account: $0.account) }
    }
}

struct AccountEditor: View {
    @EnvironmentObject private var app: AppModel
    @Environment(\.dismiss) private var dismiss
    let account: AccountEntity?
    @State private var name = ""
    @State private var balance = ""
    @State private var negative = false
    @State private var currency = ""
    @State private var icon = "bank"
    @State private var color: Int64 = 0xFF1E88E5
    @State private var deleting = false

    private var current: Int64 { app.data.balances.first { $0.accountId == account?.id }?.currentBalanceMinor ?? 0 }
    private var others: [AccountEntity] { app.data.accounts.filter { $0.id != account?.id } }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("Name", text: $name)
                    AmountField(label: account == nil ? "Starting balance" : "Balance now", currency: currency, text: $balance)
                    Toggle("Below zero", isOn: $negative)
                    CurrencyPicker(currency: $currency)
                } footer: {
                    if account != nil { Text("Changing the currency doesn't convert entries you already have.") }
                }
                IconPicker(icon: $icon, color: $color)
                if account != nil && !others.isEmpty { Button("Delete account", role: .destructive) { deleting = true } }
            }
            .editor(account == nil ? "New account" : "Edit account", canSave: !name.trimmingCharacters(in: .whitespaces).isEmpty) { await save() }
            .confirmationDialog("Delete this account?", isPresented: $deleting, titleVisibility: .visible) {
                ForEach(others) { other in
                    Button("Move entries to \(other.name)", role: .destructive) { delete(to: other.id) }
                }
            } message: {
                Text("Choose where its entries go. This can't be undone.")
            }
        }
        .onAppear(perform: load)
    }

    private func load() {
        guard currency.isEmpty else { return }
        currency = account?.currency ?? app.currency
        guard let account else { return }
        name = account.name
        balance = Amount.text(abs(current))
        negative = current < 0
        icon = account.iconKey
        color = account.colorHex
    }

    private func save() async -> Bool {
        let typed = Amount.minor(balance) * (negative ? -1 : 1)
        let before = current
        return await app.run("Account saved") {
            try await app.tracker.saveAccount(
                id: account?.id ?? 0, name: name, initialBalanceMinor: account?.initialBalanceMinor ?? typed, currency: currency,
                iconKey: icon, colorHex: color, sortOrder: account?.sortOrder ?? Int32(app.data.accounts.count)
            )
            if let account, typed != before { try await app.tracker.setAccountBalance(accountId: account.id, balanceMinor: typed) }
        }
    }

    private func delete(to other: Int64) {
        guard let account else { return }
        app.act("Account deleted") { try await app.tracker.deleteAccount(id: account.id, moveEntriesTo: other) }
        dismiss()
    }
}

// MARK: Categories

struct CategoriesView: View {
    @EnvironmentObject private var app: AppModel
    @State private var income = false
    @State private var editing: Draft?

    struct Draft: Identifiable {
        let id = UUID()
        var category: CategoryEntity?
        var income = false
    }

    var body: some View {
        let type: CategoryType = income ? .income : .expense
        let all = app.data.categories.filter { $0.type == type }
        let active = all.filter { !$0.isArchived }
        let hidden = all.filter(\.isArchived)
        ThemedList {
            Picker("Kind", selection: $income) {
                Text("Expense").tag(false)
                Text("Income").tag(true)
            }
            .pickerStyle(.segmented)
            .listRowInsets(EdgeInsets())
            .listRowBackground(Color.clear)
            Section {
                ForEach(active) { row($0) }.onMove { from, to in
                    var ids = active.map(\.id)
                    ids.move(fromOffsets: from, toOffset: to)
                    reorder(ids + hidden.map(\.id))
                }
            }
            if !hidden.isEmpty { Section("Hidden") { ForEach(hidden) { row($0) } } }
        }
        .navigationTitle("Categories")
        .toolbar {
            ToolbarItemGroup {
                EditButton()
                Button { editing = Draft(income: income) } label: { Label("Add category", systemImage: "plus") }
            }
        }
        .sheet(item: $editing) { CategoryEditor(category: $0.category, income: $0.income) }
    }

    private func reorder(_ ids: [Int64]) {
        let boxed = ids.map(\.boxed)
        app.act { try await app.tracker.reorderCategories(orderedIds: boxed) }
    }

    private func row(_ category: CategoryEntity) -> some View {
        Button { editing = Draft(category: category, income: income) } label: {
            HStack(spacing: 12) {
                CategoryBadge(iconKey: category.iconKey, color: category.colorHex)
                Text(category.name)
                Spacer()
                if category.pinnedForWidget {
                    Image(systemName: "pin.fill").font(.caption).foregroundStyle(.secondary).accessibilityLabel("On the widget")
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct CategoryEditor: View {
    @EnvironmentObject private var app: AppModel
    @Environment(\.dismiss) private var dismiss
    let category: CategoryEntity?
    let income: Bool
    @State private var name = ""
    @State private var icon = "star"
    @State private var color: Int64 = 0xFF4CAF50
    @State private var hidden = false
    @State private var pinned = false
    @State private var deleting = false

    private var used: Int { app.data.transactions.filter { $0.categoryId?.int64Value == category?.id }.count }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("Name", text: $name)
                    if !income { Toggle("Show on the widget", isOn: $pinned) }
                    if category != nil { Toggle("Hide from new entries", isOn: $hidden) }
                }
                IconPicker(icon: $icon, color: $color)
                if category != nil { Button("Delete category", role: .destructive) { deleting = true } }
            }
            .editor(category == nil ? "New category" : "Edit category", canSave: !name.trimmingCharacters(in: .whitespaces).isEmpty) {
                await app.run("Category saved") {
                    try await app.tracker.saveCategory(
                        id: category?.id ?? 0, name: name, income: income, iconKey: icon, colorHex: color, archived: hidden, pinned: pinned,
                        sortOrder: category?.sortOrder ?? Int32(app.data.categories.count)
                    )
                }
            }
            .confirmationDialog("Delete this category?", isPresented: $deleting, titleVisibility: .visible) {
                Button("Delete", role: .destructive) { remove() }
            } message: {
                Text(deleteText)
            }
        }
        .onAppear {
            guard let category, name.isEmpty else { return }
            name = category.name
            icon = category.iconKey
            color = category.colorHex
            hidden = category.isArchived
            pinned = category.pinnedForWidget
        }
    }

    private var deleteText: String {
        if used == 0 { return "No entries use it." }
        return "\(used == 1 ? "1 entry" : "\(used) entries") will be left without a category. Hiding it keeps them as they are."
    }

    private func remove() {
        guard let category else { return }
        app.act("Category deleted") { try await app.tracker.deleteCategory(id: category.id) }
        dismiss()
    }
}

/// Icon and colour for an account or category.
struct IconPicker: View {
    @Binding var icon: String
    @Binding var color: Int64

    var body: some View {
        Section("Colour") {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 8), spacing: 10) {
                ForEach(Array(Set(CategoryIcons.colors + [color])).sorted(), id: \.self) { option in
                    Button { color = option } label: {
                        Circle().fill(Color(stored: option)).frame(width: 30, height: 30)
                            .overlay { if option == color { Image(systemName: "checkmark").font(.caption.bold()).foregroundStyle(.white) } }
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Colour")
                    .accessibilityAddTraits(option == color ? .isSelected : [])
                }
            }
        }
        Section("Icon") {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 6), spacing: 12) {
                ForEach(CategoryIcons.options) { option in
                    Button { icon = option.id } label: {
                        CategoryBadge(iconKey: option.id, color: option.id == icon ? color : nil, size: 42)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(option.label)
                    .accessibilityAddTraits(option.id == icon ? .isSelected : [])
                }
            }
        }
    }
}

// MARK: Budgets

struct BudgetsView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @State private var loaded = false
    @State private var budget = ""
    @State private var income = ""
    @State private var limits: [Int64: String] = [:]

    var body: some View {
        ThemedForm {
            Section {
                AmountField(label: "Monthly budget", currency: app.currency, text: $budget)
                Toggle("Leave out rent and bills", isOn: $prefs.leaveOutFixed)
            } footer: {
                Text("Trip entries kept out of the budget never count.")
            }
            Section {
                AmountField(label: "Monthly income", currency: app.currency, text: $income)
                Stepper("\(prefs.workHours) work hours a month", value: $prefs.workHours, in: 10...400, step: 5)
            } footer: {
                Text("Used to show how much you saved, and wishlist prices as hours of work.")
            }
            Section {
                ForEach(app.data.activeCategories(income: false)) { category in
                    AmountField(label: category.name, currency: app.currency, text: limit(category.id))
                }
            } header: {
                Text("Category budgets")
            } footer: {
                Text("Leave a category empty for no limit.")
            }
        }
        .navigationTitle("Budgets and income")
        .onChange(of: budget) { _, new in if loaded { prefs.monthlyBudget = Int(Amount.minor(new)) } }
        .onChange(of: income) { _, new in if loaded { prefs.monthlyIncome = Int(Amount.minor(new)) } }
        .onAppear {
            guard !loaded else { return }
            budget = Amount.text(Int64(prefs.monthlyBudget))
            income = Amount.text(Int64(prefs.monthlyIncome))
            let budgets = app.tracker.monthlyBudgets()
            for category in app.data.activeCategories(income: false) {
                limits[category.id] = Amount.text(budgets.amountMinor(categoryId: category.id))
            }
            loaded = true
        }
        .onDisappear { app.settingsChanged() }
    }

    private func limit(_ id: Int64) -> Binding<String> {
        Binding(get: { limits[id] ?? "" }, set: { text in
            limits[id] = text
            app.tracker.setMonthlyBudget(categoryId: id, amountMinor: Amount.minor(text))
        })
    }
}

// MARK: Saved notes

struct SavedNotesView: View {
    @EnvironmentObject private var app: AppModel

    var body: some View {
        let notes = Texts.shared.sortedNotes(notes: app.data.savedNotes)
        Group {
            if notes.isEmpty {
                EmptyNote(title: "No saved notes", symbol: "text.badge.star", detail: "Notes you use are saved here and suggested when you add an entry.")
            } else {
                ThemedList { ForEach(notes, id: \.id) { row($0) } }
            }
        }
        .navigationTitle("Saved notes")
    }

    private func row(_ note: SavedItemPresetEntity) -> some View {
        LabeledContent {
            if note.isPinned { Image(systemName: "pin.fill").accessibilityLabel("Pinned") }
        } label: {
            Text(note.title)
            Text(note.useCount == 1 ? "Used once" : "Used \(note.useCount) times")
        }
        .swipeActions(edge: .leading) {
            Button(note.isPinned ? "Unpin" : "Pin") {
                app.act { _ = try await app.tracker.pinSavedNote(title: note.title, pinned: !note.isPinned) }
            }
            .tint(.orange)
        }
        .swipeActions {
            Button("Delete", role: .destructive) { app.act { try await app.tracker.deleteSavedNote(id: note.id) } }
        }
    }
}
