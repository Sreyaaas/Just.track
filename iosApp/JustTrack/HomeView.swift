import SwiftUI

struct HomeView: View {
    @StateObject private var model = HomeModel()
    @State private var adding = false

    var body: some View {
        NavigationStack {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Spent this month")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                        Text(Money.format(model.spentMinor, currency: model.currency))
                            .font(.system(size: 40, weight: .bold, design: .rounded))
                            .contentTransition(.numericText())
                    }
                    .padding(.vertical, 6)
                }
                Section("Recent") {
                    if model.entries.isEmpty {
                        Text("Nothing logged yet")
                            .foregroundStyle(.secondary)
                    }
                    ForEach(model.entries) { entry in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(entry.title).font(.body.weight(.medium))
                                if !entry.category.isEmpty && entry.category != entry.title {
                                    Text(entry.category).font(.caption).foregroundStyle(.secondary)
                                }
                            }
                            Spacer()
                            Text((entry.isExpense ? "−" : "+") + Money.format(entry.amountMinor, currency: entry.currency))
                                .font(.body.monospacedDigit())
                                .foregroundStyle(entry.isExpense ? Color.primary : Color.green)
                        }
                        .swipeActions {
                            Button(role: .destructive) {
                                Task { await model.delete(entry) }
                            } label: {
                                Label("Delete", systemImage: "trash")
                            }
                        }
                    }
                }
            }
            .navigationTitle("just.track")
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button {
                        adding = true
                    } label: {
                        Label("Add expense", systemImage: "plus")
                    }
                }
            }
            .sheet(isPresented: $adding) {
                AddExpenseView(model: model)
                    .presentationDetents([.medium, .large])
            }
            .alert("Something went wrong", isPresented: Binding(
                get: { model.errorMessage != nil },
                set: { if !$0 { model.errorMessage = nil } }
            )) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(model.errorMessage ?? "")
            }
            .task { await model.start() }
        }
    }
}
