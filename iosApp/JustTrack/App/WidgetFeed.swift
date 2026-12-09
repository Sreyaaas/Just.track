import Shared
import WidgetKit

enum WidgetFeed {
    /// Saves what the widget shows and redraws it when something changed.
    static func write(_ snapshot: LedgerSnapshot, prefs: Prefs) {
        let new = make(snapshot, hidden: prefs.widgetHideAmounts || prefs.hideAmounts, fallbackCurrency: prefs.currency)
        guard new != WidgetData.read() else { return }
        do {
            try new.write()
            WidgetCenter.shared.reloadAllTimelines()
        } catch {
            print("Widget data wasn't saved: \(error)")
        }
    }

    static func make(_ snapshot: LedgerSnapshot, hidden: Bool, fallbackCurrency: String) -> WidgetData {
        let today = Dates.shared.today()
        let currency = snapshot.accounts.first?.currency ?? fallbackCurrency
        func spent(_ filter: String) -> String {
            let view = Screens.shared.overview(
                snapshot: snapshot, filter: filter, anchorEpochDay: today, customStart: 0, customEnd: 0,
                weekStartsMonday: true, accountId: 0, income: false, categoryId: 0
            )
            return Money.shared.format(minor: view.expenseMinor, currency: currency, masked: hidden)
        }
        let active = snapshot.activeCategories(income: false)
        let pinned = active.filter(\.pinnedForWidget)
        return WidgetData(
            day: today, month: Dates.shared.monthYear(day: today), spentToday: spent("DAY"), spentThisMonth: spent("MONTH"),
            nothing: Money.shared.format(minor: 0, currency: currency, masked: hidden),
            buttons: (pinned.isEmpty ? active : pinned).prefix(8).map {
                WidgetData.Button(
                    id: $0.id, name: $0.name, symbol: CategoryIcons.symbol($0.iconKey), color: UInt32(truncatingIfNeeded: $0.colorHex & 0xFFFFFF)
                )
            }
        )
    }
}
