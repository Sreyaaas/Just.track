import Charts
import Shared
import SwiftUI

struct HomeView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.palette) private var palette

    @State private var filter = ""
    @State private var anchor = Dates.shared.today()
    @State private var customStart = Dates.shared.today() - 6
    @State private var customEnd = Dates.shared.today()
    @State private var accountId: Int64 = 0
    @State private var showIncome = false
    @State private var openCategory: Int64?
    @State private var pickingDates = false
    @State private var showMonth = false
    @State private var showUpcoming = false

    static let periods = [("DAY", "Day"), ("WEEK", "Week"), ("MONTH", "Month"), ("YEAR", "Year"), ("ALL", "All")]

    private var activeFilter: String { filter.isEmpty ? prefs.defaultPeriod : filter }

    private var layout: HomeLayout { HomeLayout(rawValue: prefs.homeLayout) ?? .ring }

    private var overview: Overview {
        Screens.shared.overview(
            snapshot: app.data, filter: activeFilter, anchorEpochDay: anchor, customStart: customStart, customEnd: customEnd,
            weekStartsMonday: prefs.weekStartsMonday, accountId: accountId, income: showIncome, categoryId: 0
        )
    }

    var body: some View {
        let view = overview
        NavigationStack {
            ThemedList(plainBackground: !prefs.backdrop) {
                Section { summary(view) }
                if prefs.showMonthStrip, let report = monthReport {
                    Section { MonthStrip(report: report) { showMonth = true } }
                }
                if !view.upcoming.isEmpty { upcoming(view.upcoming) }
                if layout == .timeline || prefs.ledgerByDay {
                    timeline(view)
                } else {
                    categories(view)
                }
            }
            .background { if prefs.backdrop { Backdrop() } }
            .navigationTitle(view.title)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { periodMenu }
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button { prefs.hideAmounts.toggle() } label: {
                        Label(prefs.hideAmounts ? "Show amounts" : "Hide amounts", systemImage: prefs.hideAmounts ? "eye.slash" : "eye")
                    }
                    Button { add(.expense) } label: { Label("Add entry", systemImage: "plus") }
                }
            }
            .sheet(isPresented: $pickingDates) { dateSheet }
            .sheet(isPresented: $showMonth) { MonthSheet() }
            .onChange(of: app.today) { _, now in anchor = now }
        }
    }

    private var monthReport: MonthReport? {
        MonthView.shared.report(
            snapshot: app.data, monthsBack: 0, budgetMinor: Int64(prefs.monthlyBudget),
            leaveOutFixed: prefs.leaveOutFixed, categoryBudgets: app.tracker.monthlyBudgets()
        )
    }

    // MARK: Period

    private var periodMenu: some View {
        Menu {
            Picker("Period", selection: Binding(get: { activeFilter }, set: pick)) {
                ForEach(Self.periods, id: \.0) { Text($0.1).tag($0.0) }
                Text("Custom dates").tag("CUSTOM")
            }
            if prefs.multiAccount {
                Picker("Account", selection: $accountId) {
                    Text("All accounts").tag(Int64(0))
                    ForEach(app.data.accounts) { Text($0.name).tag($0.id) }
                }
            }
        } label: {
            Label("Period and account", systemImage: "line.3.horizontal.decrease")
        }
    }

    private func pick(_ new: String) {
        filter = new
        anchor = app.today
        if new == "CUSTOM" { pickingDates = true }
    }

    private func canMove(_ delta: Int64, _ view: Overview) -> Bool {
        !["ALL", "CUSTOM"].contains(activeFilter) && (delta < 0 || view.canGoForward)
    }

    private func move(_ delta: Int64, _ view: Overview) {
        guard canMove(delta, view) else { return }
        withAnimation {
            anchor = Screens.shared.shift(filter: activeFilter, anchorEpochDay: anchor, delta: delta, weekStartsMonday: prefs.weekStartsMonday)
            openCategory = nil
        }
    }

    private func add(_ type: TransactionType) {
        app.entry = EntryRequest(type: type, accountId: accountId)
    }

    private var dateSheet: some View {
        NavigationStack {
            ThemedForm {
                DayPicker(label: "From", day: $customStart)
                DayPicker(label: "To", day: $customEnd)
            }
            .navigationTitle("Custom dates")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { pickingDates = false } } }
        }
        .presentationDetents([.medium])
    }

    // MARK: Summary

    private func summary(_ view: Overview) -> some View {
        VStack(spacing: 16) {
            HStack {
                Button { move(-1, view) } label: { Image(systemName: "chevron.left").padding(8) }
                    .disabled(!canMove(-1, view))
                    .accessibilityLabel("Earlier")
                Spacer()
                Picker("Show", selection: $showIncome) {
                    Text("Spent").tag(false)
                    Text("Received").tag(true)
                }
                .pickerStyle(.segmented)
                .frame(maxWidth: 220)
                Spacer()
                Button { move(1, view) } label: { Image(systemName: "chevron.right").padding(8) }
                    .disabled(!canMove(1, view))
                    .accessibilityLabel("Later")
            }
            .buttonStyle(.borderless)

            switch layout {
            case .ring: ring(view)
            case .bars:
                total(view)
                bars(view)
            case .timeline: total(view)
            }

            HStack {
                Stat(label: "Received", value: app.money(view.incomeMinor), tint: .received)
                Stat(label: "Spent", value: app.money(view.expenseMinor), tint: .spent)
                Stat(label: "Left over", value: app.money(view.incomeMinor - view.expenseMinor))
            }
            if let pace {
                VStack(alignment: .leading, spacing: 6) {
                    ProgressLine(value: Double(pace.progress), tint: pace.progress > 1 ? .spent : palette.primary)
                    Text(paceText(pace)).font(.caption).foregroundStyle(.secondary)
                }
            }
        }
        .padding(.vertical, 6)
        .contentShape(Rectangle())
        .simultaneousGesture(
            DragGesture(minimumDistance: 30).onEnded { drag in
                guard abs(drag.translation.width) > abs(drag.translation.height) * 1.5 else { return }
                move(drag.translation.width > 0 ? -1 : 1, view)
            }
        )
    }

    private var pace: BudgetPace? {
        guard activeFilter == "MONTH", anchor == app.today, !showIncome, prefs.activeTrip.isEmpty else { return nil }
        return Screens.shared.budgetPace(snapshot: app.data, budgetMinor: Int64(prefs.monthlyBudget), leaveOutFixed: prefs.leaveOutFixed)
    }

    private func paceText(_ pace: BudgetPace) -> String {
        if pace.remainingMinor <= 0 {
            return "\(app.money(-pace.remainingMinor)) over your budget of \(app.money(pace.budgetMinor))"
        }
        let days = pace.daysRemaining == 1 ? "today" : "a day for the next \(pace.daysRemaining) days"
        return "\(app.money(pace.safePerDayMinor)) \(days) keeps you within budget"
    }

    private func total(_ view: Overview) -> some View {
        Text(app.money(showIncome ? view.incomeMinor : view.expenseMinor))
            .font(.system(size: 36, weight: .bold, design: .rounded))
            .monospacedDigit()
            .minimumScaleFactor(0.5)
            .lineLimit(1)
            .contentTransition(.numericText())
    }

    private func selected(_ view: Overview) -> CategoryTotal? {
        openCategory.flatMap { id in view.categories.first { $0.category.id == id } }
    }

    private func ring(_ view: Overview) -> some View {
        Chart(view.categories, id: \.category.id) { slice in
            SectorMark(angle: .value("Amount", slice.amountMinor), innerRadius: .ratio(0.7), angularInset: 1.5)
                .cornerRadius(4)
                .foregroundStyle(Color(stored: slice.category.colorHex))
                .opacity(openCategory == nil || openCategory == slice.category.id ? 1 : 0.35)
        }
        .chartLegend(.hidden)
        .frame(height: 230)
        .background {
            if view.categories.isEmpty {
                Circle().strokeBorder(Color.primary.opacity(0.08), lineWidth: 34).padding(2)
            }
        }
        .overlay { ringCentre(view) }
        .accessibilityElement(children: .combine)
    }

    private func ringCentre(_ view: Overview) -> some View {
        let slice = selected(view)
        return VStack(spacing: 2) {
            Text(slice?.category.name ?? (showIncome ? "Received" : "Spent")).font(.subheadline).foregroundStyle(.secondary)
            Text(app.money(slice?.amountMinor ?? (showIncome ? view.incomeMinor : view.expenseMinor)))
                .font(.system(size: 28, weight: .bold, design: .rounded))
                .monospacedDigit()
                .minimumScaleFactor(0.5)
                .lineLimit(1)
            if let slice {
                Text(percent(slice.share)).font(.caption).foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: 140)
    }

    private func percent(_ share: Float) -> String { "\(Int((share * 100).rounded()))%" }

    private func bars(_ view: Overview) -> some View {
        VStack(spacing: 12) {
            ForEach(view.categories.prefix(6), id: \.category.id) { slice in
                VStack(spacing: 4) {
                    HStack {
                        Text(slice.category.name)
                        Spacer()
                        Text(app.money(slice.amountMinor)).monospacedDigit()
                    }
                    .font(.subheadline)
                    ProgressLine(value: Double(slice.share), tint: Color(stored: slice.category.colorHex))
                }
            }
        }
    }

    // MARK: Entries

    private func upcoming(_ rows: [TransactionDetailRow]) -> some View {
        Section {
            DisclosureGroup("Dated ahead (\(rows.count))", isExpanded: $showUpcoming) {
                ForEach(rows) { EntryRow(row: $0, showDate: true) }
            }
        }
    }

    @ViewBuilder
    private func categories(_ view: Overview) -> some View {
        if view.days.isEmpty {
            empty
        } else {
            Section(showIncome ? "Received by category" : "Spent by category") {
                ForEach(view.categories, id: \.category.id) { slice in
                    DisclosureGroup(isExpanded: expanded(slice.category.id)) {
                        ForEach(rows(view, slice.category.id)) { EntryRow(row: $0, showDate: true) }
                        NavigationLink("Last 6 months") { CategoryHistoryView(category: slice.category, anchor: anchor) }
                            .font(.subheadline)
                    } label: {
                        categoryLabel(slice)
                    }
                }
                if view.categories.isEmpty { Text("Nothing here for this period").foregroundStyle(.secondary) }
            }
            let others = view.days.flatMap(\.rows).filter { $0.categoryId == nil }
            if !others.isEmpty {
                Section("Without a category") { ForEach(others) { EntryRow(row: $0, showDate: true) } }
            }
        }
    }

    private func expanded(_ id: Int64) -> Binding<Bool> {
        Binding(get: { openCategory == id }, set: { open in withAnimation { openCategory = open ? id : nil } })
    }

    private func categoryLabel(_ slice: CategoryTotal) -> some View {
        HStack(spacing: 12) {
            CategoryBadge(iconKey: slice.category.iconKey, color: slice.category.colorHex)
            VStack(alignment: .leading, spacing: 2) {
                Text(slice.category.name).font(.body.weight(.medium))
                Text(percent(slice.share)).font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Text(app.money(slice.amountMinor)).monospacedDigit()
        }
    }

    private func rows(_ view: Overview, _ categoryId: Int64) -> [TransactionDetailRow] {
        view.days.flatMap(\.rows).filter { $0.categoryId?.int64Value == categoryId }
    }

    @ViewBuilder
    private func timeline(_ view: Overview) -> some View {
        if view.days.isEmpty { empty }
        ForEach(view.days) { DaySection(group: $0) }
    }

    private var empty: some View {
        Section {
            VStack(spacing: 12) {
                Text("Nothing logged for this period").foregroundStyle(.secondary)
                HStack {
                    Button("Add expense") { add(.expense) }.buttonStyle(.borderedProminent)
                    Button("Add income") { add(.income) }.buttonStyle(.bordered)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
        }
    }
}

/// A soft glow in the theme's colours behind the home screen.
private struct Backdrop: View {
    @Environment(\.palette) private var palette

    var body: some View {
        ZStack {
            palette.background
            RadialGradient(colors: [palette.container.opacity(0.7), .clear], center: .topLeading, startRadius: 0, endRadius: 420)
            RadialGradient(colors: [palette.primary.opacity(0.14), .clear], center: .topTrailing, startRadius: 0, endRadius: 360)
        }
        .ignoresSafeArea()
        .accessibilityHidden(true)
    }
}
