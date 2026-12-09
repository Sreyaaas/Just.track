import CoreImage.CIFilterBuiltins
import Shared
import SwiftUI

struct FriendDraft: Identifiable {
    let id = UUID()
    var person = ""
    var theyOweMe = true
}

/// Adds one amount between you and a friend.
struct FriendEntrySheet: View {
    @EnvironmentObject private var app: AppModel
    let draft: FriendDraft
    @State private var person = ""
    @State private var theyOweMe = true
    @State private var amount = ""
    @State private var note = ""
    @State private var day = Dates.shared.today()

    var body: some View {
        NavigationStack {
            ThemedForm {
                Picker("Who owes", selection: $theyOweMe) {
                    Text("They owe you").tag(true)
                    Text("You owe them").tag(false)
                }
                .pickerStyle(.segmented)
                Section {
                    NameField(name: $person, known: app.data.settleUp.map(\.personName))
                    AmountField(label: "Amount", currency: app.currency, text: $amount)
                    TextField("Note", text: $note)
                    DayPicker(label: "Date", day: $day)
                }
            }
            .editor("Friend entry", canSave: Amount.minor(amount) > 0 && !person.trimmingCharacters(in: .whitespaces).isEmpty) {
                await app.run("Saved") {
                    _ = try await app.tracker.addFriendEntry(
                        person: person, amountMinor: Amount.minor(amount), currency: app.currency, theyOweMe: theyOweMe,
                        note: note, dateEpochDay: day, accountId: app.mainAccountId
                    )
                }
            }
        }
        .onAppear {
            person = draft.person
            theyOweMe = draft.theyOweMe
        }
    }
}

/// A name with the people you already use as suggestions.
struct NameField: View {
    @Binding var name: String
    let known: [String]

    var body: some View {
        TextField("Name", text: $name).textInputAutocapitalization(.words)
        let ideas = known.filter { $0 != name && (name.isEmpty || $0.localizedCaseInsensitiveContains(name)) }.prefix(6)
        if !ideas.isEmpty {
            Flow { ForEach(Array(ideas), id: \.self) { idea in Chip(text: idea) { name = idea } } }
        }
    }
}

struct MonthlyEditor: View {
    @EnvironmentObject private var app: AppModel
    @State private var person = ""
    @State private var theyOweMe = true
    @State private var amount = ""
    @State private var note = ""

    var body: some View {
        NavigationStack {
            ThemedForm {
                Picker("Who owes", selection: $theyOweMe) {
                    Text("They owe you").tag(true)
                    Text("You owe them").tag(false)
                }
                .pickerStyle(.segmented)
                Section {
                    NameField(name: $person, known: app.data.settleUp.map(\.personName))
                    AmountField(label: "Every month", currency: app.currency, text: $amount)
                    TextField("Note, such as rent share", text: $note)
                } footer: {
                    Text("The first entry is added today, then on day \(Dates.shared.dayOfMonth(day: app.today)) of each month.")
                }
            }
            .editor("Repeat every month", canSave: Amount.minor(amount) > 0 && !person.trimmingCharacters(in: .whitespaces).isEmpty) {
                await app.run("Monthly entry added") {
                    try await app.tracker.addRecurringIou(
                        friend: person, amountMinor: Amount.minor(amount), currency: app.currency, theyOweMe: theyOweMe,
                        note: note, accountId: app.mainAccountId
                    )
                }
            }
        }
    }
}

struct GiftPoolEditor: View {
    @EnvironmentObject private var app: AppModel
    @State private var name = ""
    @State private var amount = ""
    @State private var includeMe = true
    @State private var people: [String] = []
    @State private var newName = ""

    private var typed: String { newName.trimmingCharacters(in: .whitespaces) }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    TextField("What it's for", text: $name)
                    AmountField(label: "Total you paid", currency: app.currency, text: $amount)
                    Toggle("Include me in the split", isOn: $includeMe)
                }
                Section("Who's chipping in") {
                    let names = people + app.data.settleUp.map(\.personName).filter { !people.contains($0) }
                    if !names.isEmpty {
                        Flow {
                            ForEach(names, id: \.self) { person in
                                Chip(text: person, on: people.contains(person)) {
                                    if people.contains(person) { people.removeAll { $0 == person } } else { people.append(person) }
                                }
                            }
                        }
                    }
                    HStack {
                        TextField("Add a name", text: $newName).onSubmit(add)
                        Button("Add", action: add).disabled(typed.isEmpty).buttonStyle(.borderless)
                    }
                }
                let count = people.count + (includeMe ? 1 : 0)
                if count > 0 && Amount.minor(amount) > 0 {
                    LabeledContent("Each pays about", value: app.money(Amount.minor(amount) / Int64(count)))
                }
            }
            .editor("Group gift", canSave: !name.trimmingCharacters(in: .whitespaces).isEmpty && Amount.minor(amount) > 0 && !people.isEmpty) {
                await app.run("Group gift added") {
                    _ = try await app.tracker.createGiftPool(
                        name: name, totalMinor: Amount.minor(amount), currency: app.currency, friends: people,
                        includeMe: includeMe, accountId: app.mainAccountId
                    )
                }
            }
        }
    }

    private func add() {
        if !typed.isEmpty && !people.contains(typed) { people.append(typed) }
        newName = ""
    }
}

struct GiftPoolView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    let id: Int64
    @State private var asking: Ask?

    private struct Ask: Identifiable {
        let id: String
        let amount: Int64
    }

    var body: some View {
        if let pool = Screens.shared.giftPools(snapshot: app.data).first(where: { $0.transactionId == id }) {
            ThemedList {
                Section {
                    LabeledContent("Total", value: app.money(pool.totalMinor, pool.currency))
                    LabeledContent("Collected", value: "\(app.money(pool.collectedMinor, pool.currency)) of \(app.money(pool.owedMinor, pool.currency))")
                    ProgressLine(value: pool.owedMinor > 0 ? Double(pool.collectedMinor) / Double(pool.owedMinor) : 0, tint: .received)
                }
                Section("People") {
                    ForEach(pool.members, id: \.name) { member in
                        HStack {
                            VStack(alignment: .leading) {
                                Text(member.name)
                                Text(member.paid ? "Paid" : "\(app.money(member.leftMinor, pool.currency)) to pay").font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            if member.paid {
                                Image(systemName: "checkmark.circle.fill").foregroundStyle(Color.received)
                            } else {
                                if prefs.payRequests { Button("Request") { asking = Ask(id: member.name, amount: member.leftMinor) } }
                                Button("Paid") { settle(pool, member) }
                            }
                        }
                        .buttonStyle(.borderless)
                    }
                }
                if let row = app.data.transaction(id: id) { Section("Entry") { EntryRow(row: row, showDate: true) } }
            }
            .navigationTitle(pool.name)
            .sheet(item: $asking) { RequestSheet(person: $0.id, amountMinor: $0.amount, currency: pool.currency, note: pool.name) }
        } else {
            EmptyNote(title: "This gift was deleted", symbol: "gift")
        }
    }

    private func settle(_ pool: GiftPool, _ member: GiftPool.Member) {
        app.act {
            if let done = try await app.tracker.settleFriend(person: member.name, amountMinor: member.leftMinor, currency: pool.currency, entryId: pool.transactionId) {
                app.say(done.message, undoId: done.undoId)
            }
        }
    }
}

/// A QR code and link a friend can use to pay you.
struct RequestSheet: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.dismiss) private var dismiss
    let person: String
    let amountMinor: Int64
    let currency: String
    let note: String

    private var service: PayService? { Payments.shared.service(name: prefs.payService) }

    private var link: String {
        guard let service, Payments.shared.supports(service: service, currency: currency) else { return "" }
        return Payments.shared.requestLink(
            service: service, handle: prefs.payHandle, amountMinor: amountMinor, currency: currency, note: note, yourName: prefs.selfName
        )
    }

    private var message: String {
        "Hi \(person), here's the link to pay \(Money.shared.format(minor: amountMinor, currency: currency, masked: false)) for \(note): \(link)"
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 20) {
                if link.isEmpty {
                    EmptyNote(title: "Payment details aren't set", symbol: "qrcode", detail: "Add how you want to be paid in More, Payment requests.")
                } else {
                    Text(Money.shared.format(minor: amountMinor, currency: currency, masked: false)).font(.largeTitle.bold())
                    if let code = QRCode.image(link) {
                        Image(uiImage: code)
                            .interpolation(.none)
                            .resizable()
                            .scaledToFit()
                            .frame(maxWidth: 240)
                            .padding(16)
                            .background(.white, in: RoundedRectangle(cornerRadius: 16))
                            .accessibilityLabel("Payment code")
                    }
                    if service?.takesAmount == false {
                        Text("This link doesn't include the amount, so the message does.").font(.footnote).foregroundStyle(.secondary)
                    }
                    ShareLink(item: message) { Label("Share request", systemImage: "square.and.arrow.up") }.buttonStyle(.borderedProminent)
                }
            }
            .padding()
            .navigationTitle("Request from \(person)")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
    }
}

enum QRCode {
    static func image(_ text: String) -> UIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage, let image = CIContext().createCGImage(output, from: output.extent) else { return nil }
        return UIImage(cgImage: image)
    }
}
