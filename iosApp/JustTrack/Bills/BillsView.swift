import Shared
import SwiftUI

struct BillsView: View {
    @EnvironmentObject private var app: AppModel
    @State private var editing: BillDraft?

    struct BillDraft: Identifiable {
        let id = UUID()
        var bill: RecurringBillEntity?
    }

    var body: some View {
        let rows = Screens.shared.bills(snapshot: app.data)
        let active = rows.filter(\.bill.isActive)
        let paused = rows.filter { !$0.bill.isActive }
        Group {
            if rows.isEmpty {
                EmptyNote(title: "No bills yet", symbol: "calendar", detail: "Add rent, subscriptions and anything else that repeats.")
            } else {
                ThemedList {
                    Section {
                        Stat(label: "About this much a month", value: app.money(active.reduce(Int64(0)) { $0 + $1.monthlyMinor }))
                    }
                    Section("Coming up") { ForEach(active, id: \.bill.id) { row($0) } }
                    if !paused.isEmpty { Section("Paused") { ForEach(paused, id: \.bill.id) { row($0) } } }
                }
            }
        }
        .navigationTitle("Bills")
        .toolbar { Button { editing = BillDraft() } label: { Label("Add bill", systemImage: "plus") } }
        .sheet(item: $editing) { BillEditor(bill: $0.bill) }
    }

    private func row(_ row: BillRow) -> some View {
        let bill = row.bill
        let category = app.data.category(id: bill.categoryId?.int64Value ?? 0)
        return VStack(alignment: .leading, spacing: 10) {
            Button { editing = BillDraft(bill: bill) } label: {
                HStack(spacing: 12) {
                    CategoryBadge(iconKey: category?.iconKey ?? "bills", color: category?.colorHex ?? 0xFF607D8B)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(bill.name).font(.body.weight(.medium))
                        Text(bill.isTrial ? "Free trial, \(due(row))" : "\(bill.billingCycle.label), \(due(row))").font(.caption)
                            .foregroundStyle(row.daysUntilDue < 0 && bill.isActive ? Color.spent : .secondary)
                    }
                    Spacer()
                    Text(app.money(bill.amountMinor, bill.currency)).monospacedDigit()
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            if bill.isActive {
                ProgressLine(value: Double(row.progress), tint: row.daysUntilDue < 0 ? .spent : .moved)
                HStack {
                    Button("Pay") { app.pay(bill) }.buttonStyle(.bordered)
                    Button("Skip") { app.skip(bill) }.buttonStyle(.borderless)
                }
                .controlSize(.small)
            }
        }
        .padding(.vertical, 2)
    }

    private func due(_ row: BillRow) -> String {
        switch row.daysUntilDue {
        case 0: "due today"
        case 1: "due tomorrow"
        case ..<0: "\(-row.daysUntilDue) \(row.daysUntilDue == -1 ? "day" : "days") late"
        case ..<15: "due in \(row.daysUntilDue) days"
        default: "due \(Dates.shared.dayMonth(day: row.bill.nextDueEpochDay))"
        }
    }
}

struct BillEditor: View {
    @EnvironmentObject private var app: AppModel
    @Environment(\.dismiss) private var dismiss
    let bill: RecurringBillEntity?

    @State private var name = ""
    @State private var subscription = true
    @State private var amount = ""
    @State private var categoryId: Int64 = 0
    @State private var accountId: Int64 = 0
    @State private var cycle: BillingCycle = .monthly
    @State private var due = Dates.shared.today()
    @State private var remindDays: Int32 = 2
    @State private var active = true
    @State private var notes = ""
    @State private var confirmDelete = false

    private var currency: String { bill?.currency ?? app.data.account(id: accountId)?.currency ?? app.currency }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    Picker("Kind", selection: $subscription) {
                        Text("Subscription").tag(true)
                        Text("Bill").tag(false)
                    }
                    .pickerStyle(.segmented)
                    TextField("Name", text: $name)
                    AmountField(label: "Amount", currency: currency, text: $amount)
                }
                Section {
                    Picker("Repeats", selection: $cycle) {
                        ForEach(BillingCycle.entries, id: \.name) { Text($0.label).tag($0) }
                    }
                    DayPicker(label: "Next due", day: $due)
                    Picker("Remind me", selection: $remindDays) {
                        Text("On the day").tag(Int32(0))
                        ForEach([1, 2, 3, 5, 7], id: \.self) { (days: Int32) in
                            Text(days == 1 ? "1 day before" : "\(days) days before").tag(days)
                        }
                        if ![0, 1, 2, 3, 5, 7].contains(remindDays) { Text("\(remindDays) days before").tag(remindDays) }
                    }
                }
                Section {
                    Picker("Category", selection: $categoryId) {
                        Text("None").tag(Int64(0))
                        ForEach(app.data.activeCategories(income: false)) { Text($0.name).tag($0.id) }
                    }
                    if app.data.accounts.count > 1 {
                        Picker("Pay from", selection: $accountId) { ForEach(app.data.accounts) { Text($0.name).tag($0.id) } }
                    }
                    TextField("Notes", text: $notes, axis: .vertical)
                    if bill != nil { Toggle("Active", isOn: $active) }
                }
                if bill != nil { Button("Delete", role: .destructive) { confirmDelete = true } }
            }
            .editor(bill == nil ? "New bill" : "Edit bill", canSave: Amount.minor(amount) > 0 && !name.trimmingCharacters(in: .whitespaces).isEmpty) {
                await app.run("Bill saved") {
                    _ = try await app.tracker.saveBill(
                        id: bill?.id ?? 0, name: name, subscription: subscription, amountMinor: Amount.minor(amount), currency: currency,
                        categoryId: categoryId, accountId: accountId, cycle: cycle, nextDueEpochDay: due, reminderDaysBefore: remindDays,
                        active: active, notes: notes
                    )
                }
            }
            .confirmationDialog("Delete this bill?", isPresented: $confirmDelete, titleVisibility: .visible) {
                Button("Delete", role: .destructive) {
                    guard let bill else { return }
                    app.act("Bill deleted") { try await app.tracker.deleteBill(id: bill.id) }
                    dismiss()
                }
            } message: {
                Text("Payments you already logged stay.")
            }
        }
        .onAppear(perform: load)
    }

    private func load() {
        accountId = app.mainAccountId
        guard let bill, name.isEmpty else { return }
        name = bill.name
        subscription = bill.kind == .subscription
        amount = Amount.text(bill.amountMinor)
        categoryId = bill.categoryId?.int64Value ?? 0
        accountId = bill.accountId
        cycle = bill.billingCycle
        due = bill.nextDueEpochDay
        remindDays = bill.reminderDaysBefore
        active = bill.isActive
        notes = bill.notes
    }
}
