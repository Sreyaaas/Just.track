import Shared
import SwiftUI

struct WishDraft: Identifiable {
    let id = UUID()
    var item: WishlistItemEntity?
    /// Text or a link shared into the app.
    var shared = ""
}

/// The database keeps a wish's priority in `coolDownDays`, as on Android.
enum WishPriority {
    static let all: [(code: Int32, label: String)] = [(1, "Must have"), (2, "Nice to have"), (3, "Someday")]

    static func code(_ stored: Int32) -> Int32 { [1, 3].contains(stored) ? stored : 2 }

    static func label(_ stored: Int32) -> String { all.first { $0.code == code(stored) }?.label ?? "" }
}

struct WishlistView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @State private var editing: WishDraft?
    @State private var status: WishlistStatus = .waiting

    private var items: [WishlistItemEntity] {
        app.data.wishlist.filter { $0.status == status }.sorted { first, second in
            let a = WishPriority.code(first.coolDownDays), b = WishPriority.code(second.coolDownDays)
            if a != b { return a < b }
            if first.createdAtEpochDay != second.createdAtEpochDay { return first.createdAtEpochDay > second.createdAtEpochDay }
            return first.id > second.id
        }
    }

    var body: some View {
        let items = self.items
        ThemedList {
            Picker("Show", selection: $status) {
                ForEach(WishlistStatus.entries, id: \.name) { Text($0.label).tag($0) }
            }
            .pickerStyle(.segmented)
            .listRowInsets(EdgeInsets())
            .listRowBackground(Color.clear)
            if items.isEmpty {
                Section { EmptyNote(title: empty, symbol: "bag") }
            } else {
                Section {
                    Stat(label: totalLabel, value: app.money(items.reduce(Int64(0)) { $0 + $1.priceMinor }), tint: status == .skipped ? .received : .primary)
                }
                Section { ForEach(items) { row($0) } }
            }
        }
        .navigationTitle("Wishlist")
        .toolbar { Button { editing = WishDraft() } label: { Label("Add to wishlist", systemImage: "plus") } }
        .sheet(item: $editing) { WishEditor(draft: $0) }
    }

    private var empty: String {
        if status == .bought { return "Nothing bought yet" }
        return status == .skipped ? "Nothing skipped yet" : "Nothing on your list"
    }

    private var totalLabel: String {
        if status == .bought { return "Spent on wishes" }
        return status == .skipped ? "Not spent" : "If you bought it all"
    }

    private func row(_ item: WishlistItemEntity) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Button { editing = WishDraft(item: item) } label: {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.title).font(.body.weight(.medium))
                        Text(details(item)).font(.caption).foregroundStyle(.secondary)
                        if !item.notes.isEmpty { Text(item.notes).font(.caption).foregroundStyle(.secondary).lineLimit(2) }
                    }
                    Spacer()
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(app.money(item.priceMinor, item.currency)).monospacedDigit()
                        let hours = prefs.workTime(item.priceMinor)
                        if !hours.isEmpty { Text(hours).font(.caption).foregroundStyle(.secondary) }
                    }
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            actions(item)
        }
        .padding(.vertical, 2)
    }

    private func actions(_ item: WishlistItemEntity) -> some View {
        HStack {
            if item.status == .waiting {
                Button("Bought it") { buy(item) }.buttonStyle(.bordered)
                Button("Skip") { mark(item, .skipped, "Skipped \(item.title)") }.buttonStyle(.borderless)
            } else {
                Button("Move back to the list") { mark(item, .waiting, "Moved back") }.buttonStyle(.borderless)
            }
            Spacer()
            if let url = link(item) { Link("Open", destination: url).buttonStyle(.borderless) }
        }
        .controlSize(.small)
    }

    /// Only web links, so a pasted or imported link can't open anything else.
    private func link(_ item: WishlistItemEntity) -> URL? {
        guard let url = URL(string: item.url), ["http", "https"].contains(url.scheme?.lowercased() ?? "") else { return nil }
        return url
    }

    private func details(_ item: WishlistItemEntity) -> String {
        guard item.status == .waiting else { return item.storeName }
        let days = app.today - item.createdAtEpochDay
        let age = days <= 0 ? "added today" : days == 1 ? "added yesterday" : "\(days) days"
        return [item.storeName, WishPriority.label(item.coolDownDays), age].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    private func buy(_ item: WishlistItemEntity) {
        let options = app.data.activeCategories(income: false)
        let category = options.first { $0.name.localizedCaseInsensitiveContains("shop") } ?? options.first { $0.iconKey == "shopping" }
        app.entry = EntryRequest(categoryId: category?.id ?? 0, amountMinor: item.priceMinor, note: item.title, wish: item)
    }

    private func mark(_ item: WishlistItemEntity, _ status: WishlistStatus, _ message: String) {
        app.act(message) {
            try await app.tracker.saveWish(
                id: item.id, title: item.title, storeName: item.storeName, url: item.url, priceMinor: item.priceMinor, currency: item.currency,
                status: status, coolDownDays: item.coolDownDays, createdAtEpochDay: item.createdAtEpochDay, notes: item.notes
            )
        }
    }
}

struct WishEditor: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.dismiss) private var dismiss
    let draft: WishDraft

    @State private var loaded = false
    @State private var title = ""
    @State private var store = ""
    @State private var url = ""
    @State private var price = ""
    @State private var priority: Int32 = 2
    @State private var notes = ""

    private var currency: String { draft.item?.currency ?? app.currency }

    var body: some View {
        let minor = Amount.minor(price)
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("What is it?", text: $title)
                    AmountField(label: "Price", currency: currency, text: $price)
                    let hours = prefs.workTime(minor)
                    if !hours.isEmpty { Text("That's \(hours)").font(.footnote).foregroundStyle(.secondary) }
                }
                Section {
                    TextField("Link", text: $url).keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
                    PasteButton(payloadType: String.self) { texts in
                        let text = texts.first ?? ""
                        Task { @MainActor in fill(text) }
                    }
                    TextField("Shop", text: $store)
                } footer: {
                    Text("Paste a product link or its shared text to fill in what it can.")
                }
                Section {
                    Picker("How much do you want it?", selection: $priority) {
                        ForEach(WishPriority.all, id: \.code) { Text($0.label).tag($0.code) }
                    }
                    TextField("Notes", text: $notes, axis: .vertical)
                }
                if let item = draft.item {
                    Button("Delete", role: .destructive) {
                        app.act("Deleted \(item.title)") { try await app.tracker.deleteWish(id: item.id) }
                        dismiss()
                    }
                }
            }
            .editor(draft.item == nil ? "Add to wishlist" : "Edit wish", canSave: minor > 0 && !title.trimmingCharacters(in: .whitespaces).isEmpty) {
                await app.run("Wishlist saved") {
                    try await app.tracker.saveWish(
                        id: draft.item?.id ?? 0, title: title, storeName: store, url: url, priceMinor: minor, currency: currency,
                        status: draft.item?.status ?? .waiting, coolDownDays: priority,
                        createdAtEpochDay: draft.item?.createdAtEpochDay ?? app.today, notes: notes
                    )
                }
            }
        }
        .onAppear(perform: load)
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let item = draft.item {
            title = item.title
            store = item.storeName
            url = item.url
            price = Amount.text(item.priceMinor)
            priority = WishPriority.code(item.coolDownDays)
            notes = item.notes
        } else if !draft.shared.isEmpty {
            fill(draft.shared)
        }
    }

    private func fill(_ text: String) {
        let found = Texts.shared.parseSharedItem(text: text)
        if !found.title.isEmpty { title = found.title }
        if !found.storeName.isEmpty { store = found.storeName }
        if !found.url.isEmpty { url = found.url }
        if let minor = found.priceMinor?.int64Value, minor > 0 { price = Amount.text(minor) }
    }
}
