import Charts
import Shared
import SwiftUI

struct TripDetailView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.dismiss) private var dismiss
    @Environment(\.palette) private var palette
    let tripName: String

    @State private var editing = false
    @State private var saving = false
    @State private var confirmDelete = false
    @State private var sharing: SharedFile?
    @State private var settling: Settling?
    @State private var asking: Settling?

    struct Settling: Identifiable {
        let id: String
        let amount: Int64
    }

    /// The trip may be renamed while this screen is open, so it is found again by its id.
    @State private var tripId: Int64 = 0

    private var trip: TripSummary? {
        app.data.trips.first { $0.tripEntity.id == tripId } ?? app.data.trip(name: tripName)
    }

    var body: some View {
        Group {
            if let trip { content(trip) } else { EmptyNote(title: "This trip was deleted", symbol: "airplane") }
        }
        .onAppear { tripId = trip?.tripEntity.id ?? 0 }
    }

    private func content(_ trip: TripSummary) -> some View {
        ThemedList {
            overview(trip)
            savings(trip)
            balances(trip)
            charts(trip)
            entries(trip)
        }
        .navigationTitle(trip.tripName)
        .toolbar { toolbar(trip) }
        .sheet(isPresented: $editing) { TripEditor(trip: trip.tripEntity) }
        .sheet(isPresented: $saving) { SavingsEditor(trip: trip.tripEntity) }
        .sheet(item: $sharing) { ShareSheet(file: $0) }
        .sheet(item: $settling) { TripSettleSheet(tripName: trip.tripName, target: $0) }
        .sheet(item: $asking) { RequestSheet(person: $0.id, amountMinor: $0.amount, currency: app.currency, note: trip.tripName) }
        .confirmationDialog("Delete \(trip.tripName)?", isPresented: $confirmDelete, titleVisibility: .visible) {
            Button("Delete trip", role: .destructive) { delete(trip) }
        } message: {
            Text("Its entries stay in your history without the trip.")
        }
    }

    private func toolbar(_ trip: TripSummary) -> some ToolbarContent {
        ToolbarItemGroup(placement: .topBarTrailing) {
            Button { app.entry = EntryRequest(tripName: trip.tripName) } label: { Label("Add entry", systemImage: "plus") }
            Menu {
                ShareLink("Share a summary", item: Texts.shared.tripSummary(trip: trip, currency: app.currency, masked: false))
                Button("Send the trip to a friend", systemImage: "paperplane") { export(trip) }
                Button("Savings goal", systemImage: "banknote") { saving = true }
                Button("Edit", systemImage: "pencil") { editing = true }
                Button("Delete", systemImage: "trash", role: .destructive) { confirmDelete = true }
            } label: {
                Label("Trip options", systemImage: "ellipsis.circle")
            }
        }
    }

    private func export(_ trip: TripSummary) {
        app.act {
            guard let text = try await app.tracker.exportTrip(tripName: trip.tripName, senderName: prefs.selfName) else { return }
            sharing = try SharedFile(text: text, name: "\(trip.tripName).justtrip.json")
        }
    }

    private func delete(_ trip: TripSummary) {
        app.act("Trip deleted") {
            try await app.tracker.deleteTrip(id: trip.tripEntity.id)
            if prefs.activeTrip == trip.tripName { prefs.activeTrip = "" }
            dismiss()
        }
    }

    // MARK: Parts

    private func overview(_ trip: TripSummary) -> some View {
        Section {
            HStack {
                Stat(label: "Your cost", value: app.money(trip.yourNetSpentMinor), tint: .spent)
                Stat(label: "Paid in all", value: app.money(trip.totalPaidGrossMinor))
                Stat(label: "A day", value: app.money(trip.dailyAverageMinor))
            }
            if let budget = trip.budgetMinor?.int64Value, budget > 0 {
                let left = budget - trip.yourNetSpentMinor
                VStack(alignment: .leading, spacing: 6) {
                    ProgressLine(value: Double(trip.yourNetSpentMinor) / Double(budget), tint: left < 0 ? .spent : palette.primary)
                    Text(left < 0 ? "\(app.money(-left)) over the budget of \(app.money(budget))" : "\(app.money(left)) left of \(app.money(budget))")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            LabeledContent("Dates", value: TripText.dates(trip.tripEntity))
            Toggle("Add new expenses to this trip", isOn: Binding(
                get: { prefs.activeTrip == trip.tripName },
                set: { prefs.activeTrip = $0 ? trip.tripName : "" }
            ))
            if !trip.tripEntity.notes.isEmpty { Text(trip.tripEntity.notes).foregroundStyle(.secondary) }
        }
    }

    @ViewBuilder
    private func savings(_ trip: TripSummary) -> some View {
        if let plan = Screens.shared.tripSavings(trip: trip.tripEntity) {
            Section("Savings") {
                VStack(alignment: .leading, spacing: 6) {
                    LabeledContent("Saved", value: "\(app.money(plan.savedMinor)) of \(app.money(plan.goalMinor))")
                    ProgressLine(value: Double(plan.progress), tint: .received)
                    Text(savingsText(plan)).font(.caption).foregroundStyle(.secondary)
                }
                Button("Update savings") { saving = true }
            }
        }
    }

    private func savingsText(_ plan: TripSavingsPlan) -> String {
        if plan.reached { return "You reached your goal" }
        if plan.outOfTime { return "\(app.money(plan.remainingMinor)) short, and the date has come" }
        if let week = plan.perWeekMinor?.int64Value, let day = plan.perDayMinor?.int64Value {
            return "Save \(app.money(week)) a week, or \(app.money(day)) a day"
        }
        return "\(app.money(plan.remainingMinor)) to go. Set a date to see how much to save."
    }

    @ViewBuilder
    private func balances(_ trip: TripSummary) -> some View {
        let people = trip.memberBalances.filter { $0.owedByMemberMinor != 0 || $0.paidBackMinor != 0 }
        if !people.isEmpty {
            Section("Who owes what") {
                ForEach(people, id: \.memberName) { person in
                    NavigationLink {
                        TripMemberView(tripName: trip.tripName, member: person.memberName)
                    } label: {
                        LabeledContent(person.memberName) { NetText(minor: person.netOwedToYouMinor) }
                    }
                    .swipeActions {
                        if person.netOwedToYouMinor > 0 {
                            Button("Settle") { settling = Settling(id: person.memberName, amount: person.netOwedToYouMinor) }.tint(.green)
                            if prefs.payRequests {
                                Button("Request") { asking = Settling(id: person.memberName, amount: person.netOwedToYouMinor) }.tint(.blue)
                            }
                        }
                    }
                }
            }
            let transfers = Screens.shared.tripTransfers(trip: trip)
            if transfers.count > 1 {
                Section("Fewest payments to settle up") {
                    ForEach(Array(transfers.enumerated()), id: \.offset) { _, transfer in
                        LabeledContent(text(transfer), value: app.money(transfer.amountMinor))
                    }
                }
            }
        }
        let recent = app.tracker.undoable().filter { $0.tripName?.lowercased() == trip.tripName.lowercased() }
        if !recent.isEmpty {
            Section("Settled in the last 24 hours") {
                ForEach(recent) { item in
                    LabeledContent("\(item.personName ?? item.title), \(app.money(item.amountMinor, item.currency))") {
                        Button("Undo") { app.undo(item.id) }.buttonStyle(.borderless)
                    }
                }
            }
        }
    }

    private func text(_ transfer: SimplifiedTransfer) -> String {
        if transfer.from == "You" { return "You pay \(transfer.to)" }
        return "\(transfer.from) pays \(transfer.to == "You" ? "you" : transfer.to)"
    }

    @ViewBuilder
    private func charts(_ trip: TripSummary) -> some View {
        let bars = Screens.shared.tripDailyBars(trip: trip)
        if bars.count > 1 {
            Section("By day") {
                Chart(Array(bars.enumerated()), id: \.offset) { index, bar in
                    BarMark(x: .value("Day", "\(index)|\(bar.label)"), y: .value("Spent", Double(bar.amountMinor) / 100))
                        .foregroundStyle(palette.primary)
                        .cornerRadius(3)
                }
                .chartXAxis {
                    AxisMarks { value in
                        AxisValueLabel {
                            if let text = value.as(String.self) { Text(text.split(separator: "|").last.map(String.init) ?? "").font(.caption2) }
                        }
                    }
                }
                .chartYAxis(prefs.hideAmounts ? .hidden : .automatic)
                .frame(height: 160)
            }
        }
        if !trip.categories.isEmpty {
            Section("Categories") {
                ForEach(trip.categories, id: \.categoryName) { item in
                    HStack {
                        CategoryBadge(iconKey: item.iconKey, color: item.colorHex, size: 30)
                        Text(item.categoryName)
                        Spacer()
                        Text(app.money(item.amountMinor)).monospacedDigit()
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func entries(_ trip: TripSummary) -> some View {
        if trip.transactions.isEmpty {
            Section { EmptyNote(title: "No entries in this trip", symbol: "list.bullet") }
        }
        ForEach(Screens.shared.groupByDay(rows: trip.transactions, accountId: nil)) { DaySection(group: $0) }
    }
}

struct TripMemberView: View {
    @EnvironmentObject private var app: AppModel
    let tripName: String
    let member: String
    @State private var settling: TripDetailView.Settling?

    private var balance: TripMemberBalance? {
        app.data.trip(name: tripName)?.memberBalances.first { $0.memberName == member }
    }

    var body: some View {
        let net = balance?.netOwedToYouMinor ?? 0
        ThemedList {
            Section {
                LabeledContent("Now") { NetText(minor: net) }
                if net > 0 { Button("Record a payment") { settling = .init(id: member, amount: net) } }
            }
            Section("Entries") {
                ForEach(balance?.entries ?? []) { row in
                    EntryRow(row: row, showDate: true)
                    let left = Splits.shared.leftFor(row: row, person: member)
                    let paid = Splits.shared.settledFor(row: row, person: member)
                    if left > 0 {
                        Button("Mark \(app.money(left, row.currency)) as paid back") { settle(row, left) }.font(.subheadline)
                    }
                    if paid > 0 {
                        Button("Reopen \(app.money(paid, row.currency)) paid back") { reopen(row) }.font(.subheadline)
                    }
                }
            }
        }
        .navigationTitle(member)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $settling) { TripSettleSheet(tripName: tripName, target: $0) }
    }

    private func settle(_ row: TransactionDetailRow, _ amount: Int64) {
        app.act {
            if let done = try await app.tracker.settleTripMember(tripName: tripName, member: member, amountMinor: amount, currency: row.currency, entryId: row.id) {
                app.say(done.message, undoId: done.undoId)
            }
        }
    }

    private func reopen(_ row: TransactionDetailRow) {
        app.act {
            let done = try await app.tracker.revertTripSettlement(tripName: tripName, member: member, entryId: row.id).boolValue
            app.say(done ? "Payment reopened" : "Nothing to reopen")
        }
    }
}

struct TripSettleSheet: View {
    @EnvironmentObject private var app: AppModel
    let tripName: String
    let target: TripDetailView.Settling
    @State private var amount = ""

    var body: some View {
        let typed = Amount.minor(amount)
        NavigationStack {
            ThemedForm {
                Section {
                    AmountField(label: "Amount", currency: app.currency, text: $amount)
                } footer: {
                    Text("Oldest entries are settled first. Your trip cost goes down by what you get back.")
                }
            }
            .editor("Payment from \(target.id)", canSave: typed > 0 && typed <= target.amount) {
                await app.run {
                    if let done = try await app.tracker.settleTripMember(
                        tripName: tripName, member: target.id, amountMinor: typed, currency: app.currency, entryId: 0
                    ) {
                        app.say(done.message, undoId: done.undoId)
                    }
                }
            }
        }
        .presentationDetents([.medium])
        .onAppear { amount = Amount.text(target.amount) }
    }
}

struct SavingsEditor: View {
    @EnvironmentObject private var app: AppModel
    let trip: TripEntity
    @State private var goal = ""
    @State private var saved = ""
    @State private var add = ""
    @State private var by: Int64?

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    AmountField(label: "Goal", currency: app.currency, text: $goal)
                    AmountField(label: "Saved so far", currency: app.currency, text: $saved)
                    AmountField(label: "Add now", currency: app.currency, text: $add)
                } footer: {
                    Text("This is only a record. Nothing moves between your accounts.")
                }
                Section {
                    OptionalDayPicker(label: "Save by a date", fallback: trip.startDateEpochDay?.int64Value ?? app.today + 30, day: $by)
                } footer: {
                    Text("Without one, the trip's start date is used.")
                }
                if trip.savingsGoalMinor != nil {
                    Button("Remove the goal", role: .destructive) { goal = "" }
                }
            }
            .editor("Savings goal", canSave: true) {
                let target = Amount.minor(goal)
                return await app.run("Savings updated") {
                    try await app.tracker.setTripSavingsGoal(
                        tripId: trip.id, goalMinor: target > 0 ? target.boxed : nil,
                        savedMinor: Amount.minor(saved) + Amount.minor(add), byEpochDay: by?.boxed
                    )
                }
            }
        }
        .onAppear {
            goal = Amount.text(trip.savingsGoalMinor?.int64Value ?? 0)
            saved = Amount.text(trip.savedMinor)
            by = trip.savingsByEpochDay?.int64Value
        }
    }
}
