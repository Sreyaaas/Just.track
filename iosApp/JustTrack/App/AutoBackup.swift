import Foundation
import Shared

/// A weekly backup in the app's own folder, visible in Files under "On My iPhone".
enum AutoBackup {
    struct PasswordMissing: LocalizedError {
        var errorDescription: String? { "The auto-backup password needs to be set again" }
    }

    static let keep = 8

    static func folder() throws -> URL {
        let documents = try FileManager.default.url(for: .documentDirectory, in: .userDomainMask, appropriateFor: nil, create: true)
        let folder = documents.appending(path: "Backups")
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder
    }

    @MainActor
    static func runIfDue(tracker: Tracker, prefs: Prefs) async {
        let today = Int(Dates.shared.today())
        guard prefs.autoBackup, today - prefs.lastAutoBackupDay >= 7 else { return }
        _ = try? await run(tracker: tracker, prefs: prefs)
    }

    @MainActor
    @discardableResult
    static func run(tracker: Tracker, prefs: Prefs, name: String = "just-track") async throws -> URL {
        var password = ""
        if UserDefaults.standard.bool(forKey: lockedKey) {
            // Never write an open file when the person asked for locked ones.
            guard let saved = BackupPassword.read() else { throw PasswordMissing() }
            password = saved
        }
        let text = try await tracker.exportBackup(password: password)
        let today = Dates.shared.today()
        let file = try folder().appending(path: "\(name)-\(Dates.shared.iso(day: today)).json")
        try text.write(to: file, atomically: true, encoding: .utf8)
        if name == "just-track" {
            prefs.lastAutoBackupDay = Int(today)
            try prune()
        }
        return file
    }

    static let lockedKey = "auto_backup_locked"

    private static func prune() throws {
        let files = try FileManager.default.contentsOfDirectory(at: folder(), includingPropertiesForKeys: nil)
            .filter { $0.lastPathComponent.hasPrefix("just-track-") && $0.pathExtension == "json" }
            .sorted { $0.lastPathComponent > $1.lastPathComponent }
        for old in files.dropFirst(keep) { try FileManager.default.removeItem(at: old) }
    }
}
