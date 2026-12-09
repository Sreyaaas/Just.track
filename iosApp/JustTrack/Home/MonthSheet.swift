import Charts
import Shared
import SwiftUI

/// One line on Home: where the month is heading.
struct MonthStrip: View {
    @EnvironmentObject private var app: AppModel
    let report: MonthReport
    let open: () -> Void

    private var text: String {
        if report.projectedMinor <= 0 { return "Log a few weeks to see where the month is heading" }
        if report.usualMonthMinor > 0 {
            return "Heading for \(app.money(report.projectedMinor)), usually \(app.money(report.usualMonthMinor))"
        }
        return "Heading for \(app.money(report.projectedMinor))"
    }

    var body: some View {
        Button(action: open) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("This month").font(.subheadline.weight(.semibold))
                    Text(text).font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "chevron.right").font(.caption).foregroundStyle(.tertiary)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct MonthSheet: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.dismiss) private var dismiss
    @State private var monthsBack: Int32 = 0

    private var report: MonthReport? {
        MonthView.shared.report(
            snapshot: app.data, monthsBack: monthsBack, budgetMinor: Int64(prefs.monthlyBudget),
            leaveOutFixed: prefs.leaveOutFixed, categoryBudgets: app.tracker.monthlyBudgets()
        )
    }

    var body: some View {
        NavigationStack {
            Group {
                if let report { content(report) } else { EmptyNote(title: "Nothing spent yet", symbol: "calendar") }
            }
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
    }

    private func content(_ report: MonthReport) -> some View {
        ThemedList {
            Section { spent(report) }
            if !report.isPastMonth && report.projectedMinor > 0 {
                Section("Likely by the end of the month") { forecast(report) }
            }
            if !report.notable.isEmpty {
                Section("Different from usual") { ForEach(report.notable, id: \.name) { usual($0) } }
            }
            if !report.budgets.isEmpty {
                Section("Category budgets") { ForEach(report.budgets, id: \.category.id) { budget($0) } }
            }
            if !report.upcomingBills.isEmpty {
                Section("Bills still to come") {
                    ForEach(Array(report.upcomingBills.enumerated()), id: \.offset) { _, item in
                        LabeledContent {
                            Text(app.money(item.bill.amountMinor, item.bill.currency))
                        } label: {
                            Text(item.bill.name)
                            Text(Dates.shared.relative(day: item.dueEpochDay))
                        }
                    }
                }
            }
        }
        .navigationTitle(report.title)
    }

    @ViewBuilder
    private func spent(_ report: MonthReport) -> some View {
        HStack {
            Button { monthsBack += 1 } label: { Image(systemName: "chevron.left") }
                .disabled(!report.canGoBack)
                .accessibilityLabel("Earlier month")
            Spacer()
            VStack {
                Text(app.money(report.spentMinor)).font(.title.bold().monospacedDigit())
                Text("spent").font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Button { monthsBack -= 1 } label: { Image(systemName: "chevron.right") }
                .disabled(monthsBack == 0)
                .accessibilityLabel("Later month")
        }
        .buttonStyle(.borderless)
        if report.usualMonthMinor > 0 { LabeledContent("A usual month", value: app.money(report.usualMonthMinor)) }
    }

    @ViewBuilder
    private func forecast(_ report: MonthReport) -> some View {
        LabeledContent("Total", value: app.money(report.projectedMinor)).font(.headline)
        LabeledContent("Day to day, \(report.daysLeft) days left", value: app.money(report.expectedDayToDayMinor))
        LabeledContent("Bills to come", value: app.money(report.expectedBillsMinor))
        if report.budgetMinor > 0 {
            LabeledContent("Against your budget", value: "\(app.money(report.projectedForBudgetMinor)) of \(app.money(report.budgetMinor))")
        }
    }

    private func usual(_ item: CategoryUsual) -> some View {
        LabeledContent {
            Text(app.money(item.diffMinor, plus: true)).foregroundStyle(item.diffMinor > 0 ? Color.spent : Color.received)
        } label: {
            Text(item.name)
            Text("\(app.money(item.spentMinor)), usually \(app.money(item.usualMinor)) by now")
        }
    }

    private func budget(_ row: CategoryBudgetRow) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            LabeledContent(row.category.name, value: "\(app.money(row.spentMinor)) of \(app.money(row.budgetMinor))")
            ProgressLine(value: Double(row.progress), tint: row.progress > 1 ? .spent : Color(stored: row.category.colorHex))
        }
    }
}

/// Six months of one category and a calendar of the chosen month.
struct CategoryHistoryView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    let category: CategoryEntity
    let anchor: Int64
    @State private var day: Int32?

    private var weekdays: [String] {
        prefs.weekStartsMonday ? ["M", "T", "W", "T", "F", "S", "S"] : ["S", "M", "T", "W", "T", "F", "S"]
    }

    var body: some View {
        let history = MonthView.shared.categoryHistory(
            snapshot: app.data, categoryId: category.id, anchorEpochDay: anchor, weekStartsMonday: prefs.weekStartsMonday
        )
        ThemedList {
            Section("Last 6 months") {
                MonthBars(months: history.months, average: history.averageMinor, tint: Color(stored: category.colorHex))
                LabeledContent("Average month", value: app.money(history.averageMinor))
                LabeledContent(history.monthTitle, value: app.money(history.currentMonthMinor))
                LabeledContent("Entries", value: "\(history.entryCount)")
            }
            Section(history.monthTitle) {
                calendar(history)
                if let day, let cell = history.days.first(where: { $0.dayOfMonth == day }) {
                    LabeledContent("Day \(day)", value: app.money(cell.amountMinor))
                }
            }
        }
        .navigationTitle(category.name)
        .navigationBarTitleDisplayMode(.inline)
    }

    private func calendar(_ history: CategoryHistory) -> some View {
        let tint = Color(stored: category.colorHex)
        return LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 7), spacing: 4) {
            ForEach(0..<7, id: \.self) { Text(weekdays[$0]).font(.caption2).foregroundStyle(.secondary) }
            ForEach(0..<Int(history.leadingBlanks), id: \.self) { _ in Color.clear.frame(height: 34) }
            ForEach(history.days, id: \.dayOfMonth) { cell in
                Button { day = cell.dayOfMonth } label: {
                    Text("\(cell.dayOfMonth)")
                        .font(.caption)
                        .frame(maxWidth: .infinity, minHeight: 34)
                        .background(tint.opacity(cell.level == 0 ? 0.06 : 0.15 + 0.17 * Double(cell.level)), in: RoundedRectangle(cornerRadius: 6))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Day \(cell.dayOfMonth), \(app.money(cell.amountMinor))")
            }
        }
    }
}

/// Monthly totals with a dashed line at the average.
struct MonthBars: View {
    @EnvironmentObject private var prefs: Prefs
    let months: [LabelledAmount]
    let average: Int64
    let tint: Color

    var body: some View {
        Chart {
            ForEach(Array(months.enumerated()), id: \.offset) { index, month in
                BarMark(x: .value("Month", index), y: .value("Spent", Double(month.amountMinor) / 100), width: .ratio(0.6))
                    .foregroundStyle(tint)
                    .cornerRadius(4)
            }
            RuleMark(y: .value("Average", Double(average) / 100))
                .lineStyle(StrokeStyle(lineWidth: 1, dash: [4]))
                .foregroundStyle(.secondary)
        }
        .chartXScale(domain: -0.6...(Double(max(months.count, 1)) - 0.4))
        .chartXAxis {
            AxisMarks(values: Array(months.indices)) { value in
                AxisValueLabel {
                    if let index = value.as(Int.self), months.indices.contains(index) { Text(months[index].label) }
                }
            }
        }
        .chartYAxis(prefs.hideAmounts ? .hidden : .automatic)
        .frame(height: 180)
    }
}

/// Fill in the days since anything was logged.
struct CatchUpSheet: View {
    @EnvironmentObject private var app: AppModel
    @Environment(\.dismiss) private var dismiss
    let plan: CatchUpPlan
    @State private var day: Int64
    @State private var added: [Added] = []

    private struct Added: Identifiable {
        let id: Int64
        let text: String
    }

    init(plan: CatchUpPlan) {
        self.plan = plan
        _day = State(initialValue: plan.days.last?.int64Value ?? Dates.shared.today())
    }

    var body: some View {
        NavigationStack {
            ThemedList {
                Section {
                    Picker("Day", selection: $day) {
                        ForEach(plan.days.map(\.int64Value).reversed(), id: \.self) { Text(Dates.shared.relative(day: $0)).tag($0) }
                    }
                }
                Section("Things you often buy") {
                    ForEach(plan.regulars, id: \.name) { regular in
                        Button { add(regular) } label: {
                            LabeledContent(regular.name, value: app.money(regular.amountMinor, regular.currency))
                        }
                    }
                    if plan.regulars.isEmpty { Text("Expenses you repeat will show here").foregroundStyle(.secondary) }
                }
                if let last = added.last {
                    Section("Added") {
                        ForEach(added) { Text($0.text) }
                        Button("Undo the last one") { remove(last) }
                    }
                }
            }
            .navigationTitle("Catch up")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
    }

    private func remove(_ item: Added) {
        app.act {
            try await app.tracker.deleteEntry(id: item.id)
            added.removeAll { $0.id == item.id }
        }
    }

    private func add(_ regular: CatchUp.Regular) {
        let chosen = day
        app.act {
            let id = try await app.tracker.saveEntry(
                existingId: 0, accountId: app.mainAccountId, categoryId: regular.categoryId?.int64Value ?? 0, type: .expense,
                transferAccountId: 0, amountMinor: regular.amountMinor, currency: regular.currency, dateEpochDay: chosen,
                note: regular.name, tripName: "", excludeFromBudget: false, splitWith: "", owedMinor: 0, splitShares: "", paidBy: ""
            ).int64Value
            added.append(Added(id: id, text: "\(regular.name), \(Dates.shared.relative(day: chosen))"))
        }
    }
}
