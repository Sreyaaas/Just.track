import Shared
import SwiftUI
import UniformTypeIdentifiers

struct BackupsView: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @AppStorage(AutoBackup.lockedKey) private var locked = false
    @State private var sharing: SharedFile?
    @State private var importing = false
    @State private var exporting = false
    @State private var settingPassword = false
    @State private var working = false

    var body: some View {
        ThemedForm {
            Section {
                Button("Export a backup") { exporting = true }
                Button("Restore a backup") { importing = true }
                Button("Export as CSV", action: csv)
            } footer: {
                Text("Backups work on both the iPhone and Android apps. Settings and category budgets aren't included.")
            }
            Section {
                Toggle("Back up every week", isOn: $prefs.autoBackup)
                Toggle("Lock with a password", isOn: Binding(get: { locked }, set: setLocked))
                LabeledContent("Last backup", value: prefs.lastAutoBackupDay == 0 ? "Never" : Dates.shared.relative(day: Int64(prefs.lastAutoBackupDay)))
                Button("Back up now") {
                    app.act("Backup saved") { _ = try await AutoBackup.run(tracker: app.tracker, prefs: prefs) }
                }
            } header: {
                Text("Automatic")
            } footer: {
                Text("Runs when you open the app. The last \(AutoBackup.keep) are in the Files app, under On My iPhone, just.track, Backups. Deleting the app deletes them, so copy one somewhere else now and then.")
            }
        }
        .navigationTitle("Backups")
        .disabled(working)
        .overlay { if working { ProgressView() } }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .plainText, .data]) { result in
            switch result {
            case .success(let url): app.openFile(url)
            case .failure(let error): app.problem = error.localizedDescription
            }
        }
        .sheet(item: $sharing) { ShareSheet(file: $0) }
        .sheet(isPresented: $exporting) {
            PasswordSheet(title: "Export a backup", button: "Export", optional: true) { password in
                Task { await export(password) }
                return true
            }
        }
        .sheet(isPresented: $settingPassword) {
            PasswordSheet(title: "Backup password", button: "Save", optional: false) { password in
                guard BackupPassword.save(password) else {
                    app.problem = "The password couldn't be saved. Automatic backups stay unlocked."
                    return false
                }
                locked = true
                return true
            }
        }
    }

    private func setLocked(_ on: Bool) {
        if on {
            settingPassword = true
        } else {
            locked = false
            BackupPassword.save(nil)
        }
    }

    private func export(_ password: String) async {
        working = true
        await app.run {
            let text = try await app.tracker.exportBackup(password: password)
            sharing = try SharedFile(text: text, name: "just-track-\(Dates.shared.iso(day: app.today)).json")
        }
        working = false
    }

    private func csv() {
        app.act {
            let text = try await app.tracker.exportCsv()
            sharing = try SharedFile(text: text, name: "just-track-\(Dates.shared.iso(day: app.today)).csv")
        }
    }
}

/// Asks for a new password twice.
struct PasswordSheet: View {
    let title: String
    let button: String
    let optional: Bool
    let done: (String) -> Bool
    private static let shortest = Int(BackupCrypto.shared.MIN_PASSWORD_LENGTH)
    @State private var first = ""
    @State private var second = ""

    private var valid: Bool {
        if first.isEmpty && second.isEmpty { return optional }
        return first == second && first.count >= PasswordSheet.shortest
    }

    private var help: String {
        optional
            ? "Leave it empty for a file anyone can read, or use at least \(PasswordSheet.shortest) characters. A forgotten password can't be recovered."
            : "At least \(PasswordSheet.shortest) characters. A forgotten password can't be recovered, and these backups can't be opened without it."
    }

    var body: some View {
        NavigationStack {
            ThemedForm {
                Section {
                    SecureField("Password", text: $first).textContentType(.newPassword)
                    SecureField("Password again", text: $second).textContentType(.newPassword)
                    if !second.isEmpty && first != second { Text("The passwords don't match").foregroundStyle(Color.spent) }
                } footer: {
                    Text(help)
                }
            }
            .editor(title, canSave: valid, saveLabel: button) { done(first) }
        }
        .presentationDetents([.medium])
    }
}

/// Replaces everything on this iPhone, so it always asks first.
struct RestoreSheet: View {
    @EnvironmentObject private var app: AppModel
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.dismiss) private var dismiss
    let text: String
    @State private var password = ""
    @State private var working = false
    @State private var confirming = false
    @State private var failure = ""

    var body: some View {
        let encrypted = app.tracker.isEncryptedBackup(text: text)
        NavigationStack {
            ThemedForm {
                Section {
                    if encrypted { SecureField("Backup password", text: $password).textContentType(.password) }
                    Button("Restore", role: .destructive) { confirming = true }.disabled(working || (encrypted && password.isEmpty))
                    if working { ProgressView() }
                    if !failure.isEmpty { Text(failure).foregroundStyle(Color.spent) }
                } footer: {
                    Text("This replaces every entry, account, trip and bill on this iPhone with the ones in the backup. A copy of what's here now is saved to Backups first.")
                }
            }
            .navigationTitle("Restore a backup")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() }.disabled(working) } }
            .confirmationDialog("Replace everything on this iPhone?", isPresented: $confirming, titleVisibility: .visible) {
                Button("Replace", role: .destructive) { restore() }
            }
        }
        .interactiveDismissDisabled(working)
    }

    private func restore() {
        working = true
        failure = ""
        Task {
            do {
                if !app.data.transactions.isEmpty { try await AutoBackup.run(tracker: app.tracker, prefs: prefs, name: "before-restore") }
                let count = try await app.tracker.restoreBackup(text: text, password: password).intValue
                app.say(count == 1 ? "Restored 1 entry" : "Restored \(count) entries")
                dismiss()
            } catch {
                failure = error.localizedDescription
            }
            working = false
        }
    }
}
