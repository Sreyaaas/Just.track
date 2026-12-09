#if DEBUG
import Shared
import SwiftUI

/// `-demo YES -screen tour` opens every sheet and inner screen in turn and saves a picture of each in
/// Documents/Tour. A screen that crashes stops the tour, so "TOUR DONE" never prints.
@MainActor
enum DemoTour {
    static func run(_ app: AppModel) async {
        setvbuf(stdout, nil, _IOLBF, 0)
        while app.data.transactions.isEmpty || app.data.trips.isEmpty { try? await Task.sleep(for: .milliseconds(100)) }
        try? await Task.sleep(for: .seconds(2))
        let folder = URL.documentsDirectory.appending(path: "Tour")
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        guard let window = scenes.first?.windows.first(where: { $0.rootViewController != nil && !$0.isHidden }),
              let root = window.rootViewController else { return print("TOUR has no window") }

        for (name, view) in await screens(app) {
            print("TOUR \(name)")
            let host = UIHostingController(rootView: Themed { view }.environmentObject(app).environmentObject(app.prefs))
            host.modalPresentationStyle = .overFullScreen
            root.present(host, animated: false)
            try? await Task.sleep(for: .seconds(1.5))
            let picture = UIGraphicsImageRenderer(bounds: window.bounds).image { _ in
                window.drawHierarchy(in: window.bounds, afterScreenUpdates: true)
            }
            try? picture.pngData()?.write(to: folder.appending(path: "\(name).png"))
            host.dismiss(animated: false)
            try? await Task.sleep(for: .seconds(0.3))
        }
        print("TOUR DONE")
    }

    private static func screens(_ app: AppModel) async -> [(String, AnyView)] {
        let data = app.data
        let food = data.categories.first { $0.name == "Food" } ?? data.categories[0]
        let split = data.transactions.first { $0.description_ == "Movie night" }
        let trip = data.trips.first
        let gift = data.transactions.first { $0.description_.hasPrefix("Gift pool") }
        let catchUp = MonthView.shared.catchUp(snapshot: data, lastLoggedMillis: Int64((Date.now.timeIntervalSince1970 - 5 * 86_400) * 1_000))

        var list: [(String, AnyView)] = []
        func sheet(_ name: String, _ view: some View) { list.append((name, AnyView(view))) }
        func inner(_ name: String, _ view: some View) { list.append((name, AnyView(NavigationStack { view }))) }

        sheet("month", MonthSheet())
        inner("category-history", CategoryHistoryView(category: food, anchor: app.today))
        sheet("catch-up", CatchUpSheet(plan: catchUp))
        sheet("income", EntrySheet(request: EntryRequest(type: .income, amountMinor: 500_000)))
        sheet("transfer", EntrySheet(request: EntryRequest(type: .transfer, amountMinor: 500_000)))
        sheet("trip-entry", EntrySheet(request: EntryRequest(amountMinor: 120_000, tripName: trip?.tripName ?? "")))
        if let split { sheet("edit-split", EntrySheet(request: EntryRequest(type: split.type, editing: split))) }
        inner("friend", FriendView(name: "Asha"))
        sheet("friend-entry", FriendEntrySheet(draft: FriendDraft(person: "Asha", theyOweMe: true)))
        sheet("settle", SettleSheet(person: "Asha", net: 256_000))
        sheet("monthly", MonthlyEditor())
        sheet("gift-new", GiftPoolEditor())
        if let gift { inner("gift", GiftPoolView(id: gift.id)) }
        sheet("request", RequestSheet(person: "Asha", amountMinor: 256_000, currency: app.currency, note: "Settle up"))
        sheet("trip-new", TripEditor(trip: nil))
        if let trip {
            sheet("trip-edit", TripEditor(trip: trip.tripEntity))
            sheet("trip-saving", SavingsEditor(trip: trip.tripEntity))
            inner("trip-member", TripMemberView(tripName: trip.tripName, member: "Asha"))
            sheet("trip-settle", TripSettleSheet(tripName: trip.tripName, target: .init(id: "Asha", amount: 520_000)))
            if let text = try? await app.tracker.exportTrip(tripName: trip.tripName, senderName: "Sam"),
               let plan = try? await app.tracker.planTripImport(fileText: text, me: "") {
                sheet("trip-import", TripImportSheet(incoming: IncomingTrip(text: text, plan: plan)))
            }
        }
        sheet("bill", BillEditor(bill: data.bills.first))
        sheet("wish", WishEditor(draft: WishDraft(item: data.wishlist.first)))
        sheet("investment", InvestmentEditor(item: data.investments.first))
        sheet("account", AccountEditor(account: data.accounts.first))
        sheet("category", CategoryEditor(category: food, income: false))
        sheet("password", PasswordSheet(title: "Export a backup", button: "Export", optional: true) { _ in true })
        sheet("restore", RestoreSheet(text: (try? await app.tracker.exportBackup(password: "")) ?? ""))
        inner("notes", SavedNotesView())
        inner("adding", EntrySettings())
        inner("about", AboutView())
        return list
    }
}
#endif
