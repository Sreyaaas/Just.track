import Shared
import SwiftUI

/// Every entry, newest first, with search. Select several to move them into a trip.
struct EntriesView: View {
    @EnvironmentObject private var app: AppModel
    @State private var query = ""
    @State private var shown = 150
    @State private var selecting = false
    @State private var selected: Set<Int64> = []
    @State private var movingToTrip = false

    private var searching: Bool { !query.trimmingCharacters(in: .whitespaces).isEmpty }

    var body: some View {
        let all = searching ? Screens.shared.search(snapshot: app.data, query: query) : app.data.transactions.filter { !($0.amountMinor == 0 && $0.tripSettledMinor > 0) }
        let groups = Screens.shared.groupByDay(rows: Array(all.prefix(shown)), accountId: nil)
        NavigationStack {
            Group {
                if all.isEmpty {
                    if searching {
                        ContentUnavailableView.search(text: query)
                    } else {
                        EmptyNote(title: "No entries yet", symbol: "list.bullet", detail: "Add one from here or from Home.")
                    }
                } else {
                    ThemedList {
                        if searching { totals(all) }
                        ForEach(groups) { group in
                            if selecting { selectable(group) } else { DaySection(group: group) }
                        }
                        if all.count > shown {
                            Button("Show older entries") { shown += 150 }
                        }
                    }
                }
            }
            .navigationTitle(selecting ? "\(selected.count) selected" : "Entries")
            .searchable(text: $query, prompt: "Note, category, person or amount")
            .onChange(of: query) { shown = 150 }
            .toolbar { toolbar }
            .confirmationDialog("Move to a trip", isPresented: $movingToTrip, titleVisibility: .visible) {
                ForEach(app.data.trips) { trip in Button(trip.tripName) { move(to: trip.tripName) } }
            } message: {
                Text("Moved entries are kept out of the monthly budget.")
            }
        }
    }

    @ToolbarContentBuilder
    private var toolbar: some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) {
            if selecting {
                Button("Move to trip") { movingToTrip = true }.disabled(selected.isEmpty || app.data.trips.isEmpty)
            }
        }
        ToolbarItemGroup(placement: .topBarTrailing) {
            Button(selecting ? "Done" : "Select") {
                selecting.toggle()
                selected = []
            }
            .disabled(app.data.transactions.isEmpty)
            if !selecting {
                Button { app.entry = EntryRequest() } label: { Label("Add entry", systemImage: "plus") }
            }
        }
    }

    private func totals(_ rows: [TransactionDetailRow]) -> some View {
        let spent = rows.filter { $0.type == .expense }.reduce(Int64(0)) { $0 + $1.amountMinor }
        let received = rows.filter { $0.type == .income }.reduce(Int64(0)) { $0 + $1.amountMinor }
        return Section {
            HStack {
                Stat(label: rows.count == 1 ? "1 entry" : "\(rows.count) entries", value: app.money(spent), tint: .spent)
                if received > 0 { Stat(label: "Received", value: app.money(received), tint: .received) }
            }
        }
    }

    private func selectable(_ group: DayGroup) -> some View {
        Section(group.title) {
            ForEach(group.rows) { row in
                Button {
                    if selected.contains(row.id) { selected.remove(row.id) } else { selected.insert(row.id) }
                } label: {
                    HStack {
                        Image(systemName: selected.contains(row.id) ? "checkmark.circle.fill" : "circle").foregroundStyle(.tint)
                        Text(row.title).lineLimit(1)
                        Spacer()
                        Text(app.money(row.amountMinor, row.currency)).monospacedDigit()
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .disabled(row.type == .transfer)
                .accessibilityAddTraits(selected.contains(row.id) ? .isSelected : [])
            }
        }
    }

    private func move(to trip: String) {
        let ids = selected.map(\.boxed)
        app.act(ids.count == 1 ? "Moved 1 entry to \(trip)" : "Moved \(ids.count) entries to \(trip)") {
            try await app.tracker.moveEntriesToTrip(ids: ids, tripName: trip, excludeFromBudget: true)
            selecting = false
            selected = []
        }
    }
}
