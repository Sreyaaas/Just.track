import Shared
import SwiftUI

struct LookSettings: View {
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        ThemedForm {
            Section("Home") {
                Picker("Layout", selection: $prefs.homeLayout) { ForEach(HomeLayout.allCases) { Text($0.label).tag($0.rawValue) } }
                Picker("Opens on", selection: $prefs.defaultPeriod) { ForEach(HomeView.periods, id: \.0) { Text($0.1).tag($0.0) } }
                Toggle("List entries by day", isOn: $prefs.ledgerByDay)
                Toggle("Month forecast", isOn: $prefs.showMonthStrip)
                Toggle("Coloured background", isOn: $prefs.backdrop)
            }
            Section("Appearance") {
                Picker("Mode", selection: $prefs.appearance) { ForEach(Appearance.allCases) { Text($0.label).tag($0.rawValue) } }
                    .pickerStyle(.segmented)
                Toggle("Animations", isOn: $prefs.animations)
                Toggle("Vibration", isOn: $prefs.haptics)
            }
            Section("Theme") { ForEach(ThemeStyle.all) { row($0) } }
        }
        .navigationTitle("Look and layout")
    }

    private func row(_ theme: ThemeStyle) -> some View {
        let colors = theme.palette(scheme)
        let chosen = prefs.theme == theme.id
        return Button { prefs.theme = theme.id } label: {
            HStack(spacing: 12) {
                HStack(spacing: -6) {
                    ForEach(Array([colors.primary, colors.container, colors.secondary].enumerated()), id: \.offset) { _, color in
                        Circle().fill(color).frame(width: 24, height: 24).overlay { Circle().strokeBorder(.primary.opacity(0.1)) }
                    }
                }
                Text(theme.name).foregroundStyle(.primary)
                Spacer()
                if chosen { Image(systemName: "checkmark").foregroundStyle(.tint) }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }
}

struct EntrySettings: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs

    var body: some View {
        ThemedForm {
            Section {
                Toggle("Suggest a category from the note", isOn: $prefs.suggestCategory)
                Toggle("Sum keys above the number pad", isOn: $prefs.calculatorKeypad)
            }
            Section {
                Toggle("Show the account filter on Home", isOn: $prefs.multiAccount)
                Toggle("Bills and subscriptions", isOn: $prefs.billsEnabled)
                Toggle("Week starts on Sunday", isOn: $prefs.weekStartsSunday)
            }
        }
        .navigationTitle("Adding entries")
        .onChange(of: prefs.billsEnabled) { app.settingsChanged() }
    }
}

struct ReminderSettings: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.openURL) private var openURL
    @State private var denied = false

    var body: some View {
        ThemedForm {
            if denied {
                Section {
                    Text("Notifications are turned off for just.track.")
                    Button("Open Settings") { if let url = URL(string: UIApplication.openNotificationSettingsURLString) { openURL(url) } }
                }
            }
            Section {
                Toggle("Remind me every day", isOn: binding(\.reminderOn))
                if prefs.reminderOn {
                    ForEach(Array(prefs.reminderClock.enumerated()), id: \.offset) { index, time in timeRow(index, time) }
                    if prefs.reminderClock.count < 4 { Button("Add a time", action: addTime) }
                }
            }
            Section {
                Toggle("Bills coming up", isOn: binding(\.billAlerts))
                Toggle("After 3 days without an entry", isOn: binding(\.quietDays))
            } footer: {
                Text("Bill reminders arrive at your first reminder time, or 9 pm.")
            }
        }
        .navigationTitle("Reminders")
        .task { denied = await Alerts.denied() }
    }

    private func timeRow(_ index: Int, _ time: DateComponents) -> some View {
        HStack {
            DatePicker("Time", selection: Binding(
                get: { Calendar.current.date(from: time) ?? Date() },
                set: { change(index, to: $0) }
            ), displayedComponents: .hourAndMinute)
            if prefs.reminderClock.count > 1 {
                Button("Remove", systemImage: "minus.circle") { remove(index) }.labelStyle(.iconOnly).buttonStyle(.borderless)
            }
        }
    }

    private func binding(_ key: ReferenceWritableKeyPath<Prefs, Bool>) -> Binding<Bool> {
        Binding(get: { prefs[keyPath: key] }, set: { on in
            prefs[keyPath: key] = on
            Task {
                if on { _ = await Alerts.allow() }
                denied = await Alerts.denied()
                app.settingsChanged()
            }
        })
    }

    private func change(_ index: Int, to date: Date) {
        var times = prefs.reminderClock
        guard times.indices.contains(index) else { return }
        times[index] = Calendar.current.dateComponents([.hour, .minute], from: date)
        prefs.setReminderClock(times)
        app.settingsChanged()
    }

    private func remove(_ index: Int) {
        var times = prefs.reminderClock
        times.remove(at: index)
        prefs.setReminderClock(times)
        app.settingsChanged()
    }

    private func addTime() {
        let used = Set(prefs.reminderClock.map { $0.hour ?? 0 })
        let hour = [9, 13, 18, 21, 22].first { !used.contains($0) } ?? 12
        prefs.setReminderClock(prefs.reminderClock + [DateComponents(hour: hour, minute: 0)])
        app.settingsChanged()
    }
}

struct SecuritySettings: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs

    var body: some View {
        ThemedForm {
            Section {
                Toggle("Hide amounts", isOn: $prefs.hideAmounts)
                Toggle("Hide amounts on the widget", isOn: $prefs.widgetHideAmounts)
            } footer: {
                Text("The eye on Home does the same as the first switch.")
            }
            Section {
                Toggle("Lock the app", isOn: Binding(get: { prefs.appLock }, set: setLock))
            } footer: {
                Text("Uses Face ID, Touch ID or your passcode each time you come back to the app.")
            }
        }
        .navigationTitle("Privacy and lock")
        .onChange(of: prefs.widgetHideAmounts) { app.settingsChanged() }
        .onChange(of: prefs.hideAmounts) { app.settingsChanged() }
    }

    private func setLock(_ on: Bool) {
        Task {
            let reason = on ? "Turn on app lock" : "Turn off app lock"
            if await AppLock.confirm(reason, unavailable: { app.problem = $0 }) { prefs.appLock = on }
        }
    }
}

struct PaymentSettings: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs

    private var service: PayService? { Payments.shared.service(name: prefs.payService) }

    var body: some View {
        ThemedForm {
            Section {
                Toggle("Payment requests", isOn: $prefs.payRequests)
            } footer: {
                Text("Adds a Request button to Friends and trips. It makes a link and a QR code for your friend. just.track never moves money.")
            }
            Section {
                TextField("Your name", text: $prefs.selfName)
            } footer: {
                Text("Shown on requests and on trips you send.")
            }
            if prefs.payRequests {
                Section {
                    Picker("Service", selection: $prefs.payService) {
                        Text("Choose").tag("")
                        ForEach(Payments.shared.services, id: \.name) { Text($0.label).tag($0.name) }
                    }
                    if let service { handle(service) }
                }
            }
        }
        .navigationTitle("Payment requests")
    }

    @ViewBuilder
    private func handle(_ service: PayService) -> some View {
        TextField(service.hint, text: $prefs.payHandle)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
        if !prefs.payHandle.isEmpty && !Payments.shared.isValid(service: service, handle: prefs.payHandle) {
            Text("That doesn't look right. It should be like \(service.hint)").font(.footnote).foregroundStyle(Color.spent)
        }
        if !Payments.shared.supports(service: service, currency: app.currency) {
            Text("\(service.label) doesn't work with \(app.currency)").font(.footnote).foregroundStyle(Color.spent)
        }
    }
}

struct AboutView: View {
    private var version: String {
        let info = Bundle.main.infoDictionary
        return "\(info?["CFBundleShortVersionString"] as? String ?? "") (\(info?["CFBundleVersion"] as? String ?? ""))"
    }

    var body: some View {
        ThemedForm {
            Section {
                LabeledContent("Version", value: version)
            } footer: {
                Text("Everything stays on this iPhone. There is no account, no ads and no tracking.")
            }
        }
        .navigationTitle("About")
    }
}
