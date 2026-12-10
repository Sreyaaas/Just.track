import Shared
import SwiftUI

struct TripsView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @State private var adding = false
    @State private var importing = false

    var body: some View {
        Group {
            if app.data.trips.isEmpty {
                EmptyNote(title: "No trips yet", symbol: "airplane", detail: "A trip keeps its spending, splits and savings together.")
            } else {
                ThemedList {
                    ForEach(app.data.trips) { trip in
                        NavigationLink { TripDetailView(tripName: trip.tripName) } label: { row(trip) }
                    }
                }
            }
        }
        .navigationTitle("Trips")
        .toolbar {
            ToolbarItemGroup {
                Button { importing = true } label: { Label("Open a shared trip", systemImage: "square.and.arrow.down") }
                Button { adding = true } label: { Label("New trip", systemImage: "plus") }
            }
        }
        .sheet(isPresented: $adding) { TripEditor(trip: nil) }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .data]) { result in
            if case .success(let url) = result { app.openFile(url) }
        }
    }

    private func row(_ trip: TripSummary) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            LabeledContent {
                Text(app.money(trip.yourNetSpentMinor)).monospacedDigit()
            } label: {
                Text(trip.tripName).font(.headline)
                Text(TripText.dates(trip.tripEntity))
            }
            if let budget = trip.budgetMinor?.int64Value, budget > 0 {
                ProgressLine(value: Double(trip.yourNetSpentMinor) / Double(budget), tint: trip.yourNetSpentMinor > budget ? .spent : .moved)
            }
            if prefs.activeTrip == trip.tripName {
                Label("New expenses go here", systemImage: "location.fill").font(.caption).foregroundStyle(.tint)
            }
        }
    }
}

enum TripText {
    static func dates(_ trip: TripEntity) -> String {
        guard let start = trip.startDateEpochDay?.int64Value else { return "No dates set" }
        guard let end = trip.endDateEpochDay?.int64Value, end != start else { return Dates.shared.dayMonthYear(day: start) }
        return "\(Dates.shared.dayMonth(day: start)) to \(Dates.shared.dayMonthYear(day: end))"
    }
}

struct TripEditor: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    let trip: TripEntity?
    @State private var name = ""
    @State private var start: Int64?
    @State private var end: Int64?
    @State private var members: [String] = []
    @State private var newMember = ""
    @State private var budget = ""
    @State private var notes = ""

    private var cleanName: String { name.trimmingCharacters(in: .whitespaces) }

    private var nameTaken: Bool {
        app.data.trips.contains { $0.tripName.lowercased() == cleanName.lowercased() && $0.tripEntity.id != (trip?.id ?? 0) }
    }

    private var valid: Bool {
        if let start, let end, end < start { return false }
        return !cleanName.isEmpty && !nameTaken
    }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("Trip name", text: $name)
                    if nameTaken { Text("You already have a trip with this name").font(.footnote).foregroundStyle(Color.spent) }
                    AmountField(label: "Budget", currency: app.currency, text: $budget)
                }
                Section {
                    OptionalDayPicker(label: "Start date", fallback: app.today, day: $start)
                    OptionalDayPicker(label: "End date", fallback: start ?? app.today, day: $end)
                    if let start, let end, end < start {
                        Text("The trip ends before it starts").font(.footnote).foregroundStyle(Color.spent)
                    }
                }
                Section("Who's going with you") {
                    ForEach(members, id: \.self) { Text($0) }.onDelete { members.remove(atOffsets: $0) }
                    HStack {
                        TextField("Add a name", text: $newMember).onSubmit(addMember)
                        Button("Add", action: addMember).buttonStyle(.borderless)
                    }
                }
                Section { TextField("Notes", text: $notes, axis: .vertical).lineLimit(2...6) }
            }
            .editor(trip == nil ? "New trip" : "Edit trip", canSave: valid) { await save() }
        }
        .onAppear(perform: load)
    }

    private func load() {
        guard let trip, name.isEmpty else { return }
        name = trip.name
        start = trip.startDateEpochDay?.int64Value
        end = trip.endDateEpochDay?.int64Value
        members = trip.membersCsv.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        budget = Amount.text(trip.budgetMinor?.int64Value ?? 0)
        notes = trip.notes
    }

    private func addMember() {
        let clean = newMember.components(separatedBy: CharacterSet(charactersIn: ",;=")).joined(separator: " ").trimmingCharacters(in: .whitespaces)
        newMember = ""
        if !clean.isEmpty && !members.contains(where: { $0.lowercased() == clean.lowercased() }) { members.append(clean) }
    }

    private func save() async -> Bool {
        addMember()
        let money = Amount.minor(budget)
        let before = trip?.name ?? ""
        let saved = await app.run("Trip saved") {
            try await app.tracker.saveTrip(
                id: trip?.id ?? 0, name: cleanName, previousName: before, startEpochDay: start?.boxed, endEpochDay: end?.boxed,
                notes: notes, membersCsv: members.joined(separator: ","), budgetMinor: money > 0 ? money.boxed : nil
            )
        }
        if saved && !before.isEmpty && prefs.activeTrip == before { prefs.activeTrip = cleanName }
        return saved
    }
}

/// What a shared trip file would add, before anything is saved.
struct TripImportSheet: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    let incoming: IncomingTrip
    @State private var me = ""
    @State private var plan: TripImportPlan?
    @State private var chosen: Set<Int64> = []

    private var current: TripImportPlan { plan ?? incoming.plan }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    LabeledContent("Trip", value: current.tripName)
                    LabeledContent("From", value: current.senderName)
                    Picker("You are", selection: $me) {
                        Text("Choose").tag("")
                        ForEach(current.choices, id: \.self) { Text($0).tag($0) }
                    }
                } footer: {
                    Text("Your name decides which share of each expense is yours.")
                }
                if !me.isEmpty {
                    Section("\(chosen.count) to add") {
                        ForEach(current.items, id: \.expense.key) { item in row(item) }
                    }
                }
            }
            .editor("Add shared trip", canSave: !me.isEmpty && !chosen.isEmpty, saveLabel: "Add") {
                let keys = chosen.map(\.boxed)
                return await app.run {
                    let count = try await app.tracker.importTrip(fileText: incoming.text, me: me, keys: keys).intValue
                    prefs.selfName = me
                    app.say(count == 1 ? "Added 1 entry" : "Added \(count) entries")
                }
            }
        }
        .onAppear { if current.choices.contains(prefs.selfName) { me = prefs.selfName } else if current.choices.count == 1 { me = current.choices[0] } }
        .task(id: me) {
            guard !me.isEmpty else { return }
            await app.run {
                plan = try await app.tracker.planTripImport(fileText: incoming.text, me: me)
                chosen = Set(current.items.filter(\.suggested).map(\.expense.key))
            }
        }
    }

    private func row(_ item: ImportItem) -> some View {
        Toggle(isOn: Binding(
            get: { chosen.contains(item.expense.key) },
            set: { on in if on { chosen.insert(item.expense.key) } else { chosen.remove(item.expense.key) } }
        )) {
            VStack(alignment: .leading, spacing: 2) {
                Text(item.expense.note.isEmpty ? item.expense.category ?? "Expense" : item.expense.note)
                Text("\(Money.shared.format(minor: item.expense.totalMinor, currency: item.expense.currency, masked: false)), \(item.expense.paidBy) paid, \(Dates.shared.dayMonth(day: item.expense.dateEpochDay))")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if let status = statusText(item.status) { Text(status).font(.caption).foregroundStyle(.tint) }
            }
        }
        .disabled(!item.selectable)
    }

    private func statusText(_ status: ImportStatus) -> String? {
        switch status.name {
        case "NEW": nil
        case "UPDATED": "Changed since you last added it"
        case "DELETED": "Deleted on their phone"
        case "DELETED_HERE": "You deleted this"
        case "KEPT": "Changed, but already paid back here"
        case "MAYBE_DUPLICATE": "Looks like one you already logged"
        case "ALREADY_HERE": "Already added"
        default: "Doesn't involve you"
        }
    }
}
