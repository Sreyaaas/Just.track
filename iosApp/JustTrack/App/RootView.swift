import Shared
import SwiftUI

struct RootView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs

    var body: some View {
        TabView(selection: $app.tab) {
            HomeView().tabItem { Label("Home", systemImage: "chart.pie") }.tag(AppTab.home)
            EntriesView().tabItem { Label("Entries", systemImage: "list.bullet") }.tag(AppTab.entries)
            AnalysisView().tabItem { Label("Analysis", systemImage: "chart.bar") }.tag(AppTab.analysis)
            FriendsView().tabItem { Label("Friends", systemImage: "person.2") }.tag(AppTab.friends)
            MoreView().tabItem { Label("More", systemImage: "ellipsis") }.tag(AppTab.more)
        }
        .overlay(alignment: .bottom) { NoticeBar().padding(.bottom, 60) }
        .sheet(item: $app.entry) { EntrySheet(request: $0) }
        .sheet(item: $app.catchUp) { CatchUpSheet(plan: $0.plan) }
        .sheet(item: $app.incomingTrip) { TripImportSheet(incoming: $0) }
        .sheet(item: $app.incomingBackup) { RestoreSheet(text: $0.text) }
        .sheet(item: $app.newWish) { WishEditor(draft: $0) }
        .confirmationDialog(
            "Delete this entry?",
            isPresented: Binding(get: { app.deleting != nil }, set: { if !$0 { app.deleting = nil } }),
            titleVisibility: .visible,
            presenting: app.deleting
        ) { row in
            Button("Delete \(row.title)", role: .destructive) { app.delete(row) }
        } message: { _ in
            Text("This can't be undone.")
        }
        .alert("That didn't work", isPresented: Binding(get: { app.problem != nil }, set: { if !$0 { app.problem = nil } })) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(app.problem ?? "")
        }
        .transaction { if !prefs.animations { $0.animation = nil } }
        .sensoryFeedback(trigger: app.notice) { _, new in prefs.haptics && new != nil ? .success : nil }
    }
}

private struct NoticeBar: View {
    @EnvironmentObject private var app: AppModel

    var body: some View {
        Group {
            if let notice = app.notice {
                HStack(spacing: 14) {
                    Text(notice.text).font(.subheadline)
                    if notice.undoId != 0 {
                        Button("Undo") {
                            app.undo(notice.undoId)
                            app.notice = nil
                        }
                        .font(.subheadline.weight(.semibold))
                    }
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 12)
                .background(.regularMaterial, in: Capsule())
                .padding(.horizontal, 20)
                .transition(.opacity)
                .task(id: notice.id) {
                    try? await Task.sleep(for: .seconds(notice.undoId == 0 ? 2.5 : 6))
                    if !Task.isCancelled { app.notice = nil }
                }
            }
        }
        .animation(.default, value: app.notice)
    }
}

enum Place: String, Hashable {
    case trips, trip, bills, wishlist, investments
    case accounts, categories, budgets, notes, backups
    case look, entry, reminders, security, payments, about
}

struct MoreView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @State private var path: [Place] = []

    var body: some View {
        NavigationStack(path: $path) {
            ThemedList {
                Section {
                    link(.trips, "Trips", "airplane", prefs.activeTrip)
                    if prefs.billsEnabled { link(.bills, "Bills and subscriptions", "calendar") }
                    link(.wishlist, "Wishlist", "bag")
                    link(.investments, "Investments", "chart.line.uptrend.xyaxis")
                }
                Section("Your data") {
                    link(.accounts, "Accounts", "creditcard")
                    link(.categories, "Categories", "square.grid.2x2")
                    link(.budgets, "Budgets and income", "gauge")
                    link(.notes, "Saved notes", "text.badge.star")
                    link(.backups, "Backups", "externaldrive")
                }
                Section("Settings") {
                    link(.look, "Look and layout", "paintbrush", ThemeStyle.named(prefs.theme).name)
                    link(.entry, "Adding entries", "keyboard")
                    link(.reminders, "Reminders", "bell")
                    link(.security, "Privacy and lock", "lock")
                    link(.payments, "Payment requests", "qrcode")
                    link(.about, "About", "info.circle")
                }
            }
            .navigationTitle("More")
            .navigationDestination(for: Place.self) { destination($0) }
            .onChange(of: app.place, initial: true) { _, place in
                guard let place else { return }
                path = [place]
                app.place = nil
            }
        }
    }

    @ViewBuilder
    private func destination(_ place: Place) -> some View {
        switch place {
        case .trips: TripsView()
        case .trip: TripDetailView(tripName: app.data.trips.first?.tripName ?? "")
        case .bills: BillsView()
        case .wishlist: WishlistView()
        case .investments: InvestmentsView()
        case .accounts: AccountsView()
        case .categories: CategoriesView()
        case .budgets: BudgetsView()
        case .notes: SavedNotesView()
        case .backups: BackupsView()
        case .look: LookSettings()
        case .entry: EntrySettings()
        case .reminders: ReminderSettings()
        case .security: SecuritySettings()
        case .payments: PaymentSettings()
        case .about: AboutView()
        }
    }

    private func link(_ place: Place, _ title: String, _ symbol: String, _ detail: String = "") -> some View {
        NavigationLink(value: place) {
            LabeledContent {
                Text(detail).lineLimit(1)
            } label: {
                Label(title, systemImage: symbol)
            }
        }
    }
}
