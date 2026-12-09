import Shared
import SwiftUI

/// Who owes whom outside trips, group gifts and monthly settle-ups.
struct FriendsView: View {
    @EnvironmentObject private var app: AppModel
    @State private var adding: FriendDraft?
    @State private var addingGift = false
    @State private var addingMonthly = false
    @State private var monthly: [RecurringIou] = []

    private var open: [SettleUpPerson] { app.data.settleUp.filter { $0.netOwedToYouMinor != 0 } }
    private var settled: [SettleUpPerson] { app.data.settleUp.filter { $0.netOwedToYouMinor == 0 } }

    var body: some View {
        let gifts = Screens.shared.giftPools(snapshot: app.data)
        NavigationStack {
            ThemedList {
                if app.data.settleUp.isEmpty && gifts.isEmpty && monthly.isEmpty {
                    Section { EmptyNote(title: "Nothing to settle", symbol: "person.2", detail: "Split an expense, or add what a friend owes you.") }
                } else {
                    summary
                }
                if !open.isEmpty { Section("To settle") { ForEach(open) { person($0) } } }
                if !gifts.isEmpty {
                    Section("Group gifts") {
                        ForEach(gifts, id: \.transactionId) { pool in
                            NavigationLink { GiftPoolView(id: pool.transactionId) } label: { gift(pool) }
                        }
                    }
                }
                if !monthly.isEmpty { monthlySection }
                recentSection
                if !settled.isEmpty { Section("Settled") { ForEach(settled) { person($0) } } }
            }
            .navigationTitle("Friends")
            .toolbar {
                Menu {
                    Button("They owe you", systemImage: "arrow.down.left") { adding = FriendDraft(theyOweMe: true) }
                    Button("You owe them", systemImage: "arrow.up.right") { adding = FriendDraft(theyOweMe: false) }
                    Button("Repeat every month", systemImage: "repeat") { addingMonthly = true }
                    Button("Group gift", systemImage: "gift") { addingGift = true }
                } label: {
                    Label("Add", systemImage: "plus")
                }
            }
            .sheet(item: $adding) { FriendEntrySheet(draft: $0) }
            .sheet(isPresented: $addingGift) { GiftPoolEditor() }
            .sheet(isPresented: $addingMonthly, onDismiss: reload) { MonthlyEditor() }
            .onAppear(perform: reload)
        }
    }

    private func reload() { monthly = app.tracker.recurringIous() }

    private var summary: some View {
        let owedToYou = open.reduce(Int64(0)) { $0 + max(0, $1.netOwedToYouMinor) }
        let youOwe = open.reduce(Int64(0)) { $0 + max(0, -$1.netOwedToYouMinor) }
        return Section {
            HStack {
                Stat(label: "Owed to you", value: app.money(owedToYou), tint: .received)
                Stat(label: "You owe", value: app.money(youOwe), tint: .spent)
            }
        }
    }

    private func person(_ person: SettleUpPerson) -> some View {
        NavigationLink { FriendView(name: person.personName) } label: {
            LabeledContent {
                NetText(minor: person.netOwedToYouMinor)
            } label: {
                Text(person.personName)
            }
        }
    }

    private func gift(_ pool: GiftPool) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            LabeledContent(pool.name, value: "\(app.money(pool.collectedMinor, pool.currency)) of \(app.money(pool.owedMinor, pool.currency))")
            ProgressLine(value: pool.owedMinor > 0 ? Double(pool.collectedMinor) / Double(pool.owedMinor) : 0, tint: .received)
        }
    }

    private var monthlySection: some View {
        Section {
            ForEach(monthly, id: \.id) { rule in
                LabeledContent {
                    Text(app.money(rule.amountMinor, rule.currency))
                } label: {
                    Text(rule.friend_)
                    Text("\(rule.theyOweMe ? "They owe you" : "You owe them") on day \(rule.dayOfMonth)\(rule.note.isEmpty ? "" : ", \(rule.note)")")
                }
                .swipeActions {
                    Button("Stop", role: .destructive) {
                        app.tracker.deleteRecurringIou(id: rule.id)
                        reload()
                    }
                }
            }
        } header: {
            Text("Every month")
        } footer: {
            Text("New months are added when you open the app.")
        }
    }

    @ViewBuilder
    private var recentSection: some View {
        let recent = app.tracker.undoable()
        if !recent.isEmpty {
            Section {
                ForEach(recent) { item in
                    LabeledContent {
                        Button("Undo") { app.undo(item.id) }.buttonStyle(.borderless)
                    } label: {
                        Text(item.title)
                        Text(app.money(item.amountMinor, item.currency))
                    }
                }
            } header: {
                Text("Last 24 hours")
            }
        }
    }
}

/// "₹500 owed to you", "You owe ₹500" or "Settled".
struct NetText: View {
    @EnvironmentObject private var app: AppModel
    let minor: Int64
    var currency: String?

    var body: some View {
        if minor == 0 {
            Text("Settled").foregroundStyle(.secondary)
        } else {
            Text(minor > 0 ? "Owes \(app.money(minor, currency))" : "You owe \(app.money(-minor, currency))")
                .monospacedDigit()
                .foregroundStyle(minor > 0 ? Color.received : Color.spent)
        }
    }
}

struct FriendView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    let name: String
    @State private var settling = false
    @State private var requesting = false
    @State private var adding: FriendDraft?
    @State private var payTo = ""
    @State private var reminder: Date?
    @State private var pickingDay = false
    @State private var reminderDay = Dates.shared.today() + 1

    private var person: SettleUpPerson? { app.data.settleUp.first { $0.personName.lowercased() == name.lowercased() } }

    var body: some View {
        let net = person?.netOwedToYouMinor ?? 0
        ThemedList {
            Section {
                HStack {
                    Stat(label: "Gave", value: app.money(person?.givenMinor ?? 0), tint: .received)
                    Stat(label: "Got", value: app.money(person?.receivedMinor ?? 0), tint: .spent)
                }
                LabeledContent("Now") { NetText(minor: net) }
                if net != 0 {
                    Button(net > 0 ? "Record a payment from them" : "Record a payment to them") { settling = true }
                }
                if net > 0 && prefs.payRequests { Button("Request payment") { requesting = true } }
                if net < 0, let link = payLink(-net) { Link("Pay \(name)", destination: link) }
            }
            if net != 0 { remindSection }
            Section {
                TextField("UPI ID or payment link", text: $payTo)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.URL)
                    .onChange(of: payTo) { _, new in prefs.setFriendPayTo(name, new) }
            } header: {
                Text("How to pay \(name)")
            } footer: {
                Text("Kept on this iPhone. just.track only opens the link and never moves money.")
            }
            entries
        }
        .navigationTitle(name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            Menu {
                Button("They owe you") { adding = FriendDraft(person: name, theyOweMe: true) }
                Button("You owe them") { adding = FriendDraft(person: name, theyOweMe: false) }
            } label: {
                Label("Add", systemImage: "plus")
            }
        }
        .sheet(isPresented: $settling) { SettleSheet(person: name, net: net) }
        .sheet(isPresented: $requesting) { RequestSheet(person: name, amountMinor: net, currency: app.currency, note: "Settle up") }
        .sheet(item: $adding) { FriendEntrySheet(draft: $0) }
        .onAppear {
            payTo = prefs.friendPayTo(name)
            reminder = Alerts.settleTimes()[name]
        }
    }

    private func payLink(_ minor: Int64) -> URL? {
        URL(string: Payments.shared.payFriendLink(savedPayTo: payTo, friend: name, amountMinor: minor, currency: app.currency))
    }

    private var remindSection: some View {
        Section {
            if let reminder {
                LabeledContent("Reminder", value: reminder.formatted(date: .abbreviated, time: .shortened))
                Button("Remove reminder", role: .destructive) { remind(nil) }
            } else {
                Menu("Remind me") {
                    ForEach(Reminders.shared.choices(), id: \.label) { choice in
                        Button(choice.label) { remind(Date(timeIntervalSince1970: Double(choice.atMillis) / 1000)) }
                    }
                    Button("Pick a day") { pickingDay = true }
                }
            }
            if pickingDay {
                DayPicker(label: "Day", day: $reminderDay)
                Button("Set reminder") {
                    pickingDay = false
                    remind(Date(timeIntervalSince1970: Double(Reminders.shared.onDay(epochDay: reminderDay).atMillis) / 1000))
                }
                .disabled(reminderDay < app.today)
            }
        }
    }

    private func remind(_ date: Date?) {
        Task {
            if date != nil, !(await Alerts.allow()) {
                app.problem = "Allow notifications for just.track in the Settings app to use reminders."
                return
            }
            await Alerts.setSettle(name, at: date)
            reminder = date
        }
    }

    @ViewBuilder
    private var entries: some View {
        if let rows = person?.recentEntries, !rows.isEmpty {
            Section("Entries") {
                ForEach(rows) { row in
                    EntryRow(row: row, showDate: true)
                    let left = Splits.shared.leftFor(row: row, person: name)
                    let paid = Splits.shared.settledFor(row: row, person: name)
                    if left > 0 {
                        Button("Mark \(app.money(left, row.currency)) as paid back") { settle(row, left) }.font(.subheadline)
                    }
                    if paid > 0 {
                        Button("Reopen \(app.money(paid, row.currency)) paid back") { reopen(row) }.font(.subheadline)
                    }
                }
            }
        }
    }

    private func settle(_ row: TransactionDetailRow, _ amount: Int64) {
        app.act {
            if let done = try await app.tracker.settleFriend(person: name, amountMinor: amount, currency: row.currency, entryId: row.id) {
                app.say(done.message, undoId: done.undoId)
            }
        }
    }

    private func reopen(_ row: TransactionDetailRow) {
        app.act {
            let done = try await app.tracker.revertFriendSettlement(person: name, entryId: row.id).boolValue
            app.say(done ? "Payment reopened" : "Nothing to reopen")
        }
    }
}

/// Records money paid back. When you owe them, the payment is saved as money you gave.
struct SettleSheet: View {
    @EnvironmentObject private var app: AppModel
    let person: String
    let net: Int64
    @State private var amount = ""

    var body: some View {
        let typed = Amount.minor(amount)
        NavigationStack {
            ThemedForm {
                Section {
                    AmountField(label: "Amount", currency: app.currency, text: $amount)
                } footer: {
                    Text(net > 0 ? "Oldest entries are settled first. Your spending goes down by what you get back." : "Saved as an expense from your main account.")
                }
            }
            .editor(net > 0 ? "Payment from \(person)" : "Payment to \(person)", canSave: typed > 0 && typed <= abs(net)) { await save(typed) }
        }
        .presentationDetents([.medium])
        .onAppear { amount = Amount.text(abs(net)) }
    }

    private func save(_ typed: Int64) async -> Bool {
        await app.run {
            if net > 0 {
                if let done = try await app.tracker.settleFriend(person: person, amountMinor: typed, currency: app.currency, entryId: 0) {
                    app.say(done.message, undoId: done.undoId)
                } else {
                    app.say("There are no entries left to settle")
                }
            } else {
                _ = try await app.tracker.addFriendEntry(
                    person: person, amountMinor: typed, currency: app.currency, theyOweMe: true, note: "Settled up",
                    dateEpochDay: app.today, accountId: app.mainAccountId
                )
                app.say("Payment to \(person) saved")
            }
        }
    }
}
