import Foundation

/// What the app leaves for the widget to show. Amounts are already formatted, and hidden ones stay hidden.
struct WidgetData: Codable, Equatable {
    struct Button: Codable, Equatable, Identifiable {
        let id: Int64
        let name: String
        let symbol: String
        let color: UInt32
    }

    /// The day these amounts are for, as days since 1970 on the phone's calendar.
    let day: Int64
    let month: String
    let spentToday: String
    let spentThisMonth: String
    /// Shown for today once the day has changed.
    let nothing: String
    let buttons: [Button]

    static let sample = WidgetData(
        day: 0, month: "This month", spentToday: "₹0", spentThisMonth: "₹0", nothing: "₹0",
        buttons: [
            Button(id: 0, name: "Food", symbol: "fork.knife", color: 0x4CAF50),
            Button(id: 0, name: "Transport", symbol: "tram.fill", color: 0x2196F3),
        ]
    )

    private static let group = "group.com.justtrack.app"

    private static var file: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?.appending(path: "widget.json")
    }

    /// Nil when nothing was written yet, or the app was built without the App Group.
    static func read() -> WidgetData? {
        guard let file, let data = try? Data(contentsOf: file) else { return nil }
        return try? JSONDecoder().decode(WidgetData.self, from: data)
    }

    func write() throws {
        guard let file = Self.file else { return }
        try JSONEncoder().encode(self).write(to: file, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }
}
