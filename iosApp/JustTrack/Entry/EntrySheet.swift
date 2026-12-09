import Shared
import SwiftUI

/// Add or edit an entry: amount, note, category, date, account, trip and who it is split with.
struct EntrySheet: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.dismiss) private var dismiss

    let request: EntryRequest

    @State private var loaded = false
    @State private var type: TransactionType = .expense
    @State private var amount = ""
    @State private var spentIn = ""
    @State private var rate = ""
    @State private var note = ""
    @State private var categoryId: Int64 = 0
    @State private var pickedCategory = false
    @State private var showAllCategories = false
    @State private var day = Dates.shared.today()
    @State private var accountId: Int64 = 0
    @State private var toAccountId: Int64 = 0
    @State private var trip = ""
    @State private var offBudget = false
    @State private var split = SplitState()
    @State private var firstSplit = SplitState()
    @State private var saving = false
    @State private var confirmDelete = false
    @FocusState private var focus: Field?

    private enum Field { case amount, note }

    private var editing: TransactionDetailRow? { request.editing }
    private var account: AccountEntity? { app.data.account(id: accountId) ?? app.data.accounts.first }
    private var currency: String { editing?.currency ?? account?.currency ?? app.currency }
    private var typedMinor: Int64 { Amount.minor(amount) }

    /// The amount in the account's currency.
    private var totalMinor: Int64 {
        guard spentIn != currency, !spentIn.isEmpty else { return typedMinor }
        return Currencies.shared.convert(amountMinor: typedMinor, rate: rateValue)
    }

    private var rateValue: Double { Double(rate.replacingOccurrences(of: ",", with: ".")) ?? 0 }

    /// Part of the split has been paid back, so changing the amount or the split would leave the sums wrong.
    private var paidBack: Bool { (editing?.tripSettledMinor ?? 0) > 0 }

    private var plan: SplitPlan {
        split.plan(total: totalMinor, inTrip: !trip.isEmpty)
    }

    /// Nothing about the split changed, so its stored fields go back exactly as they were.
    private var splitUntouched: Bool {
        guard let editing else { return false }
        return split == firstSplit && totalMinor == editing.amountMinor && trip.isEmpty == (editing.tripTag ?? "").isEmpty && type == editing.type
    }

    private var canSave: Bool {
        guard loaded, !saving, totalMinor > 0 else { return false }
        if type == .transfer { return toAccountId != 0 && toAccountId != accountId }
        if type == .expense && split.on && !splitUntouched { return plan.valid }
        return true
    }

    var body: some View {
        NavigationStack {
            ThemedForm {
                if request.bill == nil && !paidBack { typePicker }
                amountSection
                if request.bill == nil {
                    noteSection
                    if type != .transfer { categorySection }
                }
                whenSection
                if request.bill == nil && type != .transfer {
                    if type == .expense || !trip.isEmpty { tripSection }
                    if type == .expense { splitSection }
                }
                if editing != nil {
                    Button("Delete entry", role: .destructive) { confirmDelete = true }
                }
            }
            .scrollDismissesKeyboard(.interactively)
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { toolbar }
            .confirmationDialog("Delete this entry?", isPresented: $confirmDelete, titleVisibility: .visible) {
                Button("Delete", role: .destructive) {
                    if let editing { app.delete(editing) }
                    dismiss()
                }
            } message: {
                Text("This can't be undone.")
            }
        }
        .interactiveDismissDisabled(saving)
        .onAppear(perform: load)
        .onChange(of: currency) { old, new in
            guard loaded else { return }
            if spentIn == old { spentIn = new } else { updateRate() }
        }
        .task(id: note + type.name) { await suggest() }
    }

    private var title: String {
        if let bill = request.bill { return "Pay \(bill.name)" }
        return editing == nil ? "New entry" : "Edit entry"
    }

    @ToolbarContentBuilder
    private var toolbar: some ToolbarContent {
        ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
        ToolbarItem(placement: .confirmationAction) { Button("Save", action: save).disabled(!canSave) }
        ToolbarItemGroup(placement: .keyboard) {
            if focus == .amount && prefs.calculatorKeypad {
                ForEach(["+", "-", "*", "/"], id: \.self) { sign in
                    Button(["*": "×", "/": "÷", "-": "−"][sign] ?? sign) { amount += sign }.font(.title3)
                }
            }
            Spacer()
            Button("Done") { focus = nil }
        }
    }

    // MARK: Sections

    private var typePicker: some View {
        Picker("Type", selection: $type) {
            Text("Expense").tag(TransactionType.expense)
            Text("Income").tag(TransactionType.income)
            if app.data.accounts.count > 1 || type == .transfer { Text("Transfer").tag(TransactionType.transfer) }
        }
        .pickerStyle(.segmented)
        .listRowBackground(Color.clear)
        .listRowInsets(EdgeInsets())
        .onChange(of: type) { old, _ in
            guard loaded, old != type else { return }
            if app.data.category(id: categoryId)?.type.name != type.name {
                categoryId = 0
                pickedCategory = false
            }
        }
    }

    private var amountSection: some View {
        Section {
            HStack(spacing: 8) {
                Menu {
                    Picker("Currency", selection: $spentIn) {
                        ForEach(Array(Set(Currencies.shared.all + [currency])).sorted(), id: \.self) { Text($0).tag($0) }
                    }
                } label: {
                    Text(Money.shared.symbol(currency: spentIn.isEmpty ? currency : spentIn)).font(.title2)
                }
                .disabled(paidBack || request.bill != nil)
                .accessibilityLabel("Currency")
                TextField("0", text: $amount)
                    .font(.system(size: 40, weight: .bold, design: .rounded))
                    .keyboardType(.decimalPad)
                    .focused($focus, equals: .amount)
                    .disabled(paidBack)
                    .accessibilityLabel("Amount")
            }
            if spentIn != currency && !spentIn.isEmpty {
                LabeledContent("1 \(spentIn) in \(currency)") {
                    TextField("Rate", text: $rate).keyboardType(.decimalPad).multilineTextAlignment(.trailing)
                }
                LabeledContent("Saved as", value: app.money(totalMinor, currency))
            } else if amount.contains(where: { "+-*/".contains($0) }) {
                LabeledContent("Total", value: app.money(typedMinor, currency))
            }
        } footer: {
            if paidBack {
                Text("Part of this has been paid back. To change the amount or the split, reopen the payment in Friends or the trip first.")
            } else if spentIn != currency && !spentIn.isEmpty {
                Text("The rate is approximate. Change it to match what you paid.")
            }
        }
        .onChange(of: spentIn) { if loaded { updateRate() } }
    }

    private func updateRate() {
        rate = Currencies.shared.rateText(rate: Currencies.shared.rate(from: spentIn, to: currency))
    }

    private var noteSection: some View {
        Section {
            TextField("Note", text: $note)
                .focused($focus, equals: .note)
                .submitLabel(.done)
            let ideas = Screens.shared.noteSuggestions(snapshot: app.data, typed: note, income: type == .income, limit: 8).filter { $0 != note }
            if type != .transfer && editing == nil && !ideas.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack { ForEach(ideas, id: \.self) { idea in Chip(text: idea) { note = idea } } }
                }
            }
        }
    }

    private var categorySection: some View {
        let all = app.data.activeCategories(income: type == .income)
        let shown = showAllCategories || all.count <= 8 ? all : front(all)
        return Section("Category") {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8, alignment: .top), count: 4), spacing: 12) {
                ForEach(shown) { category in
                    Button {
                        categoryId = categoryId == category.id ? 0 : category.id
                        pickedCategory = true
                    } label: {
                        VStack(spacing: 4) {
                            CategoryBadge(iconKey: category.iconKey, color: category.colorHex, size: 46)
                                .overlay {
                                    if categoryId == category.id {
                                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                                            .strokeBorder(Color(stored: category.colorHex), lineWidth: 2.5)
                                    }
                                }
                            Text(category.name).font(.caption2).lineLimit(2).multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(categoryId == category.id ? .isSelected : [])
                }
            }
            .padding(.vertical, 4)
            if all.count > 8 {
                Button(showAllCategories ? "Show fewer" : "Show all \(all.count)") { showAllCategories.toggle() }.font(.subheadline)
            }
        }
    }

    /// The first eight, always including the chosen one.
    private func front(_ all: [CategoryEntity]) -> [CategoryEntity] {
        let first = Array(all.prefix(8))
        guard categoryId != 0, !first.contains(where: { $0.id == categoryId }), let chosen = all.first(where: { $0.id == categoryId }) else { return first }
        return first.dropLast() + [chosen]
    }

    private var whenSection: some View {
        Section {
            DayPicker(label: "Date", day: $day)
            if type == .transfer || app.data.accounts.count > 1 {
                Picker(type == .transfer ? "From" : "Account", selection: $accountId) {
                    ForEach(app.data.accounts) { Text($0.name).tag($0.id) }
                }
            }
            if type == .transfer {
                Picker("To", selection: $toAccountId) {
                    Text("Choose").tag(Int64(0))
                    ForEach(app.data.accounts.filter { $0.id != accountId }) { Text($0.name).tag($0.id) }
                }
            }
        }
    }

    private var tripSection: some View {
        Section {
            Picker("Trip", selection: $trip) {
                Text("None").tag("")
                ForEach(tripNames, id: \.self) { Text($0).tag($0) }
            }
            .disabled(paidBack)
            if !trip.isEmpty { Toggle("Keep out of the monthly budget", isOn: $offBudget) }
        }
        .onChange(of: trip) { old, new in
            if loaded && old.isEmpty && !new.isEmpty { offBudget = true }
        }
    }

    private var tripNames: [String] {
        var names = app.data.trips.map(\.tripName)
        if !trip.isEmpty && !names.contains(trip) { names.append(trip) }
        return names
    }

    private var splitSection: some View {
        Section {
            if paidBack {
                LabeledContent("Split with", value: (split.people + [split.payer]).filter { !$0.isEmpty }.joined(separator: ", "))
            } else {
                Toggle("Split with others", isOn: $split.on)
                if split.on {
                    SplitEditor(split: $split, known: knownPeople, total: totalMinor, currency: currency, plan: plan)
                }
            }
        }
    }

    private var knownPeople: [String] {
        let members = trip.isEmpty ? [] : app.data.trip(name: trip)?.members ?? []
        return members.isEmpty ? app.data.settleUp.map(\.personName) : members
    }

    // MARK: Loading and saving

    private func load() {
        guard !loaded else { return }
        type = request.type
        categoryId = request.categoryId
        pickedCategory = request.categoryId != 0
        note = request.note
        amount = Amount.text(request.amountMinor)
        accountId = app.data.account(id: request.accountId) != nil ? request.accountId : app.mainAccountId
        toAccountId = app.data.accounts.first { $0.id != accountId }?.id ?? 0
        if let row = editing {
            type = row.type
            amount = Amount.text(row.amountMinor)
            note = row.description_
            categoryId = row.categoryId?.int64Value ?? 0
            pickedCategory = true
            day = row.dateEpochDay
            accountId = row.accountId
            toAccountId = row.transferAccountId?.int64Value ?? toAccountId
            trip = row.tripTag ?? ""
            offBudget = row.excludeFromBudget
            split = SplitState(row: row)
        } else if request.bill == nil && type == .expense {
            trip = request.tripName.isEmpty ? prefs.activeTrip : request.tripName
            if app.data.trip(name: trip) == nil { trip = "" }
            offBudget = !trip.isEmpty
        }
        firstSplit = split
        spentIn = currency
        if editing == nil && request.amountMinor == 0 { focus = .amount }
        Task { @MainActor in loaded = true }
    }

    private func suggest() async {
        guard prefs.suggestCategory, type != .transfer, !pickedCategory, note.trimmingCharacters(in: .whitespaces).count >= 2 else { return }
        try? await Task.sleep(for: .milliseconds(200))
        guard !Task.isCancelled, let id = try? await app.tracker.suggestCategory(type: type, note: note).int64Value else { return }
        if id != 0 && !pickedCategory && !Task.isCancelled { categoryId = id }
    }

    private var finalNote: String {
        let text = note.trimmingCharacters(in: .whitespaces)
        guard spentIn != currency else { return text }
        let foreign = Money.shared.format(minor: typedMinor, currency: spentIn, masked: false)
        if text.contains(foreign) { return text }
        return text.isEmpty ? foreign : "\(text) (\(foreign))"
    }

    private func save() {
        saving = true
        Task {
            let saved = await app.run { try await write() }
            saving = false
            if saved { dismiss() }
        }
    }

    private func write() async throws {
        let tracker = app.tracker
        if let bill = request.bill {
            if let done = try await tracker.payBill(billId: bill.id, accountId: accountId, amountMinor: totalMinor, dateEpochDay: day) {
                app.say(done.message, undoId: done.undoId)
            }
            return
        }

        var money = totalMinor
        var splitWith = "", owed: Int64 = 0, shares = "", paidBy = ""
        if splitUntouched, let row = editing {
            splitWith = row.tripSplitWith ?? ""
            owed = row.tripOwedMinor
            shares = row.tripSplitShares ?? ""
            paidBy = row.tripPaidBy ?? ""
        } else if type == .expense && split.on {
            let plan = self.plan
            money = plan.amountMinor
            splitWith = plan.splitWith
            owed = plan.owedMinor
            shares = plan.shares
            paidBy = plan.paidBy
        }
        _ = try await tracker.saveEntry(
            existingId: editing?.id ?? 0, accountId: accountId, categoryId: type == .transfer ? 0 : categoryId, type: type,
            transferAccountId: type == .transfer ? toAccountId : 0, amountMinor: money, currency: currency, dateEpochDay: day,
            note: finalNote, tripName: type == .transfer ? "" : trip, excludeFromBudget: !trip.isEmpty && offBudget,
            splitWith: splitWith, owedMinor: owed, splitShares: shares, paidBy: paidBy
        )
        if let wish = request.wish {
            try await tracker.saveWish(
                id: wish.id, title: wish.title, storeName: wish.storeName, url: wish.url, priceMinor: wish.priceMinor, currency: wish.currency,
                status: .bought, coolDownDays: wish.coolDownDays, createdAtEpochDay: wish.createdAtEpochDay, notes: wish.notes
            )
        }
        app.say(editing == nil ? "Entry added" : "Entry saved")
    }
}

/// The split as the person is editing it.
struct SplitState: Equatable {
    enum Way: String, CaseIterable {
        case equal = "Equally", full = "All of it", custom = "Custom"
        var mode: SplitMode {
            switch self {
            case .equal: .equal
            case .full: .full
            case .custom: .custom
            }
        }
    }

    var on = false
    var people: [String] = []
    /// Empty when you paid.
    var payer = ""
    var way = Way.equal
    var custom: [String: String] = [:]
    var mine = ""

    init() {}

    init(row: TransactionDetailRow) {
        let names = (row.tripSplitWith ?? "").split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        payer = (row.tripPaidBy ?? "").trimmingCharacters(in: .whitespaces)
        on = !names.isEmpty || !payer.isEmpty
        guard on else { return }
        if !payer.isEmpty {
            way = row.tripOwedMinor >= row.amountMinor ? .full : .custom
            mine = Amount.text(row.tripOwedMinor)
            return
        }
        people = names
        let shares = Splits.shared.decode(raw: row.tripSplitShares)
        guard !shares.isEmpty else { return }
        let gross = row.amountMinor + row.tripSettledMinor
        let stored = Dictionary(shares.map { ($0.name, $0.amountMinor) }, uniquingKeysWith: { first, _ in first })
        way = Way.allCases.dropLast().first { candidate in
            let plan = Splits.shared.plan(totalMinor: gross, people: names, payer: "", mode: candidate.mode, custom: [], mineMinor: 0, inTrip: false)
            let planned = Splits.shared.decode(raw: plan.shares)
            return planned.count == stored.count && planned.allSatisfy { stored[$0.name] == $0.amountMinor }
        } ?? .custom
        custom = stored.mapValues { Amount.text($0) }
        mine = Amount.text(max(0, gross - stored.values.reduce(0, +)))
    }

    func plan(total: Int64, inTrip: Bool) -> SplitPlan {
        Splits.shared.plan(
            totalMinor: total, people: on ? people : [], payer: on ? payer : "", mode: way.mode,
            custom: people.map { PersonShare(name: $0, amountMinor: Amount.minor(custom[$0] ?? "")) },
            mineMinor: Amount.minor(mine), inTrip: inTrip
        )
    }
}

struct SplitEditor: View {
    @EnvironmentObject private var app: AppModel
    @Binding var split: SplitState
    let known: [String]
    let total: Int64
    let currency: String
    let plan: SplitPlan
    @State private var newName = ""

    private var names: [String] {
        var all: [String] = []
        for name in split.people + [split.payer] + known where !name.isEmpty {
            if !all.contains(where: { $0.lowercased() == name.lowercased() }) { all.append(name) }
        }
        return all
    }

    var body: some View {
        if !names.isEmpty {
            Flow { ForEach(names, id: \.self) { name in Chip(text: name, on: chosen(name)) { toggle(name) } } }
        }
        HStack {
            TextField("Add a name", text: $newName).submitLabel(.done).onSubmit(addName)
            Button("Add", action: addName).disabled(newName.trimmingCharacters(in: .whitespaces).isEmpty)
        }
        .buttonStyle(.borderless)

        if !split.people.isEmpty || !split.payer.isEmpty {
            Picker("Paid by", selection: $split.payer) {
                Text("You").tag("")
                ForEach(names.filter { chosen($0) }, id: \.self) { Text($0).tag($0) }
            }
            Picker("Split", selection: $split.way) {
                Text("Equally").tag(SplitState.Way.equal)
                Text(split.payer.isEmpty ? "All theirs" : "All yours").tag(SplitState.Way.full)
                Text("Custom").tag(SplitState.Way.custom)
            }
            .pickerStyle(.segmented)
            if split.way == .custom { customFields }
            result
        }
    }

    @ViewBuilder
    private var customFields: some View {
        if split.payer.isEmpty {
            ForEach(split.people, id: \.self) { name in
                AmountField(label: name, currency: currency, text: Binding(get: { split.custom[name] ?? "" }, set: { split.custom[name] = $0 }))
            }
        }
        AmountField(label: "Your share", currency: currency, text: $split.mine)
    }

    @ViewBuilder
    private var result: some View {
        if total <= 0 {
            Text("Enter an amount to see the shares").font(.footnote).foregroundStyle(.secondary)
        } else if split.payer.isEmpty && split.way == .custom && plan.leftMinor != 0 {
            Text(plan.leftMinor > 0 ? "\(app.money(plan.leftMinor, currency)) left to assign" : "\(app.money(-plan.leftMinor, currency)) too much")
                .font(.footnote)
                .foregroundStyle(plan.valid ? Color.secondary : Color.spent)
        } else if plan.valid {
            Text(split.payer.isEmpty ? "They owe you \(app.money(plan.owedMinor, currency))" : "You owe \(split.payer) \(app.money(plan.owedMinor, currency))")
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
    }

    private func chosen(_ name: String) -> Bool {
        split.people.contains { $0.lowercased() == name.lowercased() } || split.payer.lowercased() == name.lowercased()
    }

    private func toggle(_ name: String) {
        if chosen(name) {
            split.people.removeAll { $0.lowercased() == name.lowercased() }
            if split.payer.lowercased() == name.lowercased() { split.payer = "" }
        } else {
            split.people.append(name)
        }
    }

    /// Commas, semicolons and equals signs separate people in the database, so names can't contain them.
    private func addName() {
        let clean = newName.components(separatedBy: CharacterSet(charactersIn: ",;=")).joined(separator: " ").trimmingCharacters(in: .whitespaces)
        newName = ""
        if !clean.isEmpty && !chosen(clean) { split.people.append(clean) }
    }
}
