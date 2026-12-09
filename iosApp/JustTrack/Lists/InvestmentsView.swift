import Shared
import SwiftUI

struct InvestmentDraft: Identifiable {
    let id = UUID()
    var item: InvestmentEntity?
}

/// A manual record of what you hold. Values only change when you update them.
struct InvestmentsView: View {
    @EnvironmentObject private var app: AppModel
    @State private var editing: InvestmentDraft?

    var body: some View {
        let items = app.data.investments
        Group {
            if items.isEmpty {
                EmptyNote(title: "No investments yet", symbol: "chart.line.uptrend.xyaxis", detail: "Record what you put in and what it's worth now.")
            } else {
                ThemedList {
                    Section { totals(items) }
                    ForEach(InvestmentKind.entries, id: \.name) { kind in
                        let group = items.filter { $0.kind == kind }
                        if !group.isEmpty { Section(kindLabel(kind)) { ForEach(group) { row($0) } } }
                    }
                }
            }
        }
        .navigationTitle("Investments")
        .toolbar { Button { editing = InvestmentDraft() } label: { Label("Add investment", systemImage: "plus") } }
        .sheet(item: $editing) { InvestmentEditor(item: $0.item) }
    }

    private func totals(_ items: [InvestmentEntity]) -> some View {
        let put = items.reduce(Int64(0)) { $0 + $1.investedMinor }
        let now = items.reduce(Int64(0)) { $0 + $1.currentValueMinor }
        return HStack {
            Stat(label: "Put in", value: app.money(put))
            Stat(label: "Worth now", value: app.money(now))
            Stat(label: "Change", value: app.money(now - put, plus: true), tint: now >= put ? .received : .spent)
        }
    }

    private func row(_ item: InvestmentEntity) -> some View {
        let change = item.currentValueMinor - item.investedMinor
        let percent = item.investedMinor > 0 ? Double(change) / Double(item.investedMinor) * 100 : 0
        return Button { editing = InvestmentDraft(item: item) } label: {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(item.name).font(.body.weight(.medium))
                    Text("Put in \(app.money(item.investedMinor, item.currency))").font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                VStack(alignment: .trailing, spacing: 2) {
                    Text(app.money(item.currentValueMinor, item.currency)).monospacedDigit()
                    Text("\(app.money(change, item.currency, plus: true)) (\(String(format: "%.1f", percent))%)")
                        .font(.caption)
                        .foregroundStyle(change >= 0 ? Color.received : Color.spent)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

private func kindLabel(_ kind: InvestmentKind) -> String {
    if kind == .mutualFund { return "Mutual funds" }
    return kind == .stock ? "Stocks" : "Other"
}

struct InvestmentEditor: View {
    @EnvironmentObject private var app: AppModel
    @Environment(\.dismiss) private var dismiss
    let item: InvestmentEntity?
    @State private var name = ""
    @State private var kind: InvestmentKind = .mutualFund
    @State private var put = ""
    @State private var now = ""
    @State private var day = Dates.shared.today()
    @State private var notes = ""

    private var currency: String { item?.currency ?? app.currency }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("Name", text: $name)
                    Picker("Kind", selection: $kind) { ForEach(InvestmentKind.entries, id: \.name) { Text(kindLabel($0)).tag($0) } }
                }
                Section {
                    AmountField(label: "Put in", currency: currency, text: $put)
                    AmountField(label: "Worth now", currency: currency, text: $now)
                    DayPicker(label: "Bought on", day: $day)
                    TextField("Notes", text: $notes, axis: .vertical)
                } footer: {
                    Text("Leave the current value empty to use what you put in.")
                }
                if let item {
                    Button("Delete", role: .destructive) {
                        app.act("Deleted \(item.name)") { try await app.tracker.deleteInvestment(id: item.id) }
                        dismiss()
                    }
                }
            }
            .editor(item == nil ? "New investment" : "Edit investment", canSave: Amount.minor(put) > 0 && !name.trimmingCharacters(in: .whitespaces).isEmpty) {
                let invested = Amount.minor(put)
                let value = now.isEmpty ? invested : Amount.minor(now)
                return await app.run("Investment saved") {
                    try await app.tracker.saveInvestment(
                        id: item?.id ?? 0, name: name, kind: kind, investedMinor: invested, currentValueMinor: value,
                        currency: currency, dateEpochDay: day, notes: notes
                    )
                }
            }
        }
        .onAppear {
            guard let item, name.isEmpty else { return }
            name = item.name
            kind = item.kind
            put = Amount.text(item.investedMinor)
            now = item.currentValueMinor == 0 ? "0" : Amount.text(item.currentValueMinor)
            day = item.dateEpochDay
            notes = item.notes
        }
    }
}
