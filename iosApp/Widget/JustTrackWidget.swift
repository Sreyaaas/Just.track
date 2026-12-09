import SwiftUI
import WidgetKit

@main
struct JustTrackWidgets: WidgetBundle {
    var body: some Widget {
        SpentWidget()
        QuickAddWidget()
    }
}

struct SpentEntry: TimelineEntry {
    let date: Date
    let data: WidgetData
    /// The app hasn't written anything yet.
    var empty = false

    private var day: Int64 {
        var calendar = Calendar(identifier: .gregorian)
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        calendar.timeZone = .gmt
        return Int64((calendar.date(from: parts)?.timeIntervalSince1970 ?? 0) / 86_400)
    }

    private var sameMonth: Bool {
        var calendar = Calendar(identifier: .gregorian)
        let now = calendar.dateComponents([.year, .month], from: date)
        calendar.timeZone = .gmt
        return calendar.dateComponents([.year, .month], from: Date(timeIntervalSince1970: Double(data.day) * 86_400)) == now
    }

    var today: String { day == data.day ? data.spentToday : data.nothing }
    var month: String { sameMonth ? data.spentThisMonth : data.nothing }
}

struct Feed: TimelineProvider {
    func placeholder(in context: Context) -> SpentEntry { SpentEntry(date: .now, data: .sample) }

    func getSnapshot(in context: Context, completion: @escaping (SpentEntry) -> Void) { completion(entry(at: .now)) }

    func getTimeline(in context: Context, completion: @escaping (Timeline<SpentEntry>) -> Void) {
        let midnight = Calendar.current.startOfDay(for: Calendar.current.date(byAdding: .day, value: 1, to: .now) ?? .now)
        completion(Timeline(entries: [entry(at: .now), entry(at: midnight)], policy: .after(midnight.addingTimeInterval(60))))
    }

    private func entry(at date: Date) -> SpentEntry {
        guard let data = WidgetData.read() else { return SpentEntry(date: date, data: .sample, empty: true) }
        return SpentEntry(date: date, data: data)
    }
}

private let addLink = URL(string: "justtrack://entry?type=EXPENSE")!

struct SpentWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "spent", provider: Feed()) { entry in
            SpentView(entry: entry).containerBackground(.background, for: .widget).widgetURL(addLink)
        }
        .configurationDisplayName("Spent")
        .description("Today and this month. Tap to add an expense.")
        .supportedFamilies([.systemSmall, .accessoryRectangular, .accessoryCircular, .accessoryInline])
    }
}

private struct SpentView: View {
    @Environment(\.widgetFamily) private var family
    let entry: SpentEntry

    var body: some View {
        switch family {
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                Image(systemName: "plus").font(.title2.weight(.semibold))
            }
            .accessibilityLabel("Add an expense")
        case .accessoryInline:
            Text("Today \(entry.today)")
        case .accessoryRectangular:
            VStack(alignment: .leading) {
                Text("Spent today").font(.caption)
                Text(entry.today).font(.headline)
                Text("\(entry.month) this month").font(.caption)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        default:
            VStack(alignment: .leading, spacing: 4) {
                Text("Spent today").font(.caption).foregroundStyle(.secondary)
                Text(entry.today).font(.system(size: 26, weight: .bold, design: .rounded)).minimumScaleFactor(0.5).lineLimit(1)
                Spacer()
                Text(entry.empty ? "Open just.track once to start" : "\(entry.month) this month").font(.caption).foregroundStyle(.secondary)
                Label("Add", systemImage: "plus.circle.fill").font(.subheadline.weight(.semibold)).foregroundStyle(.tint)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        }
    }
}

struct QuickAddWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "quick-add", provider: Feed()) { entry in
            QuickAddView(entry: entry).containerBackground(.background, for: .widget).widgetURL(addLink)
        }
        .configurationDisplayName("Quick add")
        .description("One tap to log in a category. Choose which ones in Categories.")
        .supportedFamilies([.systemMedium])
    }
}

private struct QuickAddView: View {
    let entry: SpentEntry

    var body: some View {
        VStack(spacing: 10) {
            HStack {
                Text("Today \(entry.today)").font(.subheadline.weight(.semibold))
                Spacer()
                Text("\(entry.month) this month").font(.caption).foregroundStyle(.secondary)
            }
            if entry.empty {
                Text("Open just.track once to start").font(.footnote).foregroundStyle(.secondary).frame(maxHeight: .infinity)
            } else {
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 4), spacing: 6) {
                    ForEach(entry.data.buttons) { button($0) }
                }
            }
        }
    }

    private func button(_ item: WidgetData.Button) -> some View {
        let tint = Color(red: Double(item.color >> 16 & 0xFF) / 255, green: Double(item.color >> 8 & 0xFF) / 255, blue: Double(item.color & 0xFF) / 255)
        return Link(destination: URL(string: "justtrack://entry?type=EXPENSE&categoryId=\(item.id)") ?? addLink) {
            VStack(spacing: 2) {
                Image(systemName: item.symbol).font(.system(size: 16, weight: .semibold)).foregroundStyle(tint)
                Text(item.name).font(.system(size: 10)).lineLimit(1)
            }
            .frame(maxWidth: .infinity, minHeight: 40)
            .background(tint.opacity(0.14), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
    }
}
