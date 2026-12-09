import Charts
import Shared
import SwiftUI

/// Where the money went over one, three, six or twelve months, or this year.
struct AnalysisView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.palette) private var palette
    @State private var months: Int32 = 1

    var body: some View {
        let report = Screens.shared.analysis(
            snapshot: app.data, months: months, monthlyIncomeMinor: Int64(prefs.monthlyIncome), weekStartsMonday: prefs.weekStartsMonday
        )
        NavigationStack {
            ThemedList {
                Picker("Period", selection: $months) {
                    Text("Month").tag(Int32(1))
                    Text("3 mo").tag(Int32(3))
                    Text("6 mo").tag(Int32(6))
                    Text("12 mo").tag(Int32(12))
                    Text("Year").tag(Int32(0))
                }
                .pickerStyle(.segmented)
                .listRowInsets(EdgeInsets())
                .listRowBackground(Color.clear)

                if report.totalMinor == 0 {
                    Section { EmptyNote(title: "Nothing spent in this period", symbol: "chart.bar") }
                } else {
                    Section { headline(report) }
                    if months == 1 { paceSection(report) } else { monthSection(report) }
                    categorySection(report)
                    changeSection(report)
                    weekdaySection(report)
                    detailSections(report)
                }
            }
            .navigationTitle(report.title)
        }
    }

    @ViewBuilder
    private func headline(_ report: AnalysisReport) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Spent").font(.subheadline).foregroundStyle(.secondary)
            Text(app.money(report.totalMinor)).font(.system(size: 34, weight: .bold, design: .rounded)).monospacedDigit()
            if let text = comparison(report) { Text(text).font(.footnote).foregroundStyle(.secondary) }
        }
        .accessibilityElement(children: .combine)
        HStack(alignment: .bottom) {
            Stat(label: "A day", value: app.money(report.dailyAverageMinor))
            Stat(label: "Without rent and bills", value: app.money(report.everydayDailyAverageMinor))
            if let saved = report.savedPercent { Stat(label: "Saved", value: "\(saved)%") }
        }
    }

    private func comparison(_ report: AnalysisReport) -> String? {
        guard report.previousMinor > 0 else { return nil }
        let change = report.totalMinor - report.previousMinor
        let before = report.comparedSoFar ? "by this point last time" : "the period before"
        if change == 0 { return "The same as \(before)" }
        return "\(app.money(abs(change))) \(change > 0 ? "more" : "less") than \(before)"
    }

    private struct PacePoint: Identifiable {
        let id: String
        let line: String
        let day: Int
        let amount: Double
    }

    private func points(_ report: AnalysisReport) -> [PacePoint] {
        let lines = [("This month", report.paceCurrent), ("Last month", report.pacePrevious), ("Average", report.paceAverage)]
        return lines.flatMap { name, values in
            values.enumerated().map { PacePoint(id: "\(name)\($0.offset)", line: name, day: $0.offset + 1, amount: $0.element.doubleValue / 100) }
        }
    }

    private func paceSection(_ report: AnalysisReport) -> some View {
        Section("Running total") {
            Chart(points(report)) { point in
                LineMark(x: .value("Day", point.day), y: .value("Spent", point.amount), series: .value("Line", point.line))
                    .foregroundStyle(by: .value("Line", point.line))
                    .lineStyle(StrokeStyle(lineWidth: point.line == "This month" ? 3 : 1.5, dash: point.line == "Average" ? [4] : []))
            }
            .chartForegroundStyleScale(["This month": palette.primary, "Last month": Color.secondary, "Average": palette.secondary])
            .chartYAxis(prefs.hideAmounts ? .hidden : .automatic)
            .frame(height: 200)
        }
    }

    private func monthSection(_ report: AnalysisReport) -> some View {
        Section("By month") {
            MonthBars(months: report.months, average: report.monthlyAverageMinor, tint: palette.primary)
            LabeledContent("Average month", value: app.money(report.monthlyAverageMinor))
        }
    }

    private func categorySection(_ report: AnalysisReport) -> some View {
        Section("Categories") {
            ForEach(Array(report.categories.enumerated()), id: \.offset) { _, item in
                VStack(spacing: 6) {
                    HStack(spacing: 10) {
                        CategoryBadge(iconKey: item.iconKey, color: item.colorHex?.int64Value, size: 30)
                        Text(item.name).lineLimit(1)
                        Spacer()
                        Text(app.money(item.totalMinor)).monospacedDigit()
                    }
                    ProgressLine(value: Double(item.share), tint: item.colorHex.map { Color(stored: $0.int64Value) } ?? .gray)
                }
                .accessibilityElement(children: .combine)
            }
        }
    }

    @ViewBuilder
    private func changeSection(_ report: AnalysisReport) -> some View {
        if !report.rose.isEmpty || !report.fell.isEmpty {
            Section("Biggest changes") {
                ForEach(Array((report.rose + report.fell).enumerated()), id: \.offset) { _, change in
                    LabeledContent {
                        Text(app.money(change.changeMinor, plus: true)).foregroundStyle(change.changeMinor > 0 ? Color.spent : Color.received)
                    } label: {
                        Text(change.name)
                        Text("\(app.money(change.currentMinor)), was \(app.money(change.previousMinor))")
                    }
                }
            }
        }
    }

    private func weekdaySection(_ report: AnalysisReport) -> some View {
        Section("Average by weekday") {
            Chart(Array(report.weekdays.enumerated()), id: \.offset) { _, day in
                BarMark(x: .value("Day", day.label), y: .value("Average", Double(day.amountMinor) / 100))
                    .foregroundStyle(palette.primary)
                    .cornerRadius(4)
            }
            .chartYAxis(prefs.hideAmounts ? .hidden : .automatic)
            .frame(height: 160)
        }
    }

    @ViewBuilder
    private func detailSections(_ report: AnalysisReport) -> some View {
        Section("Fixed and everyday") {
            LabeledContent("Rent, bills and subscriptions", value: app.money(report.fixedMinor))
            LabeledContent("Everything else", value: app.money(report.everydayMinor))
        }
        if report.smallSpends.count > 0 {
            Section("Small spends") {
                LabeledContent("\(report.smallSpends.count) under \(app.money(report.smallSpends.thresholdMinor))", value: app.money(report.smallSpends.totalMinor))
                ForEach(report.smallSpends.repeated, id: \.note) { item in
                    LabeledContent("\(item.note), \(item.count) times", value: app.money(item.totalMinor))
                }
            }
        }
        Section("Biggest spends") { ForEach(report.biggest) { EntryRow(row: $0, showDate: true) } }
    }
}
