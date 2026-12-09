import Shared
import SwiftUI

struct CategoryBadge: View {
    let iconKey: String?
    let color: Int64?
    var size: CGFloat = 36

    var body: some View {
        let tint = color.map { Color(stored: $0) } ?? .gray
        Image(systemName: CategoryIcons.symbol(iconKey))
            .font(.system(size: size * 0.44, weight: .semibold))
            .foregroundStyle(tint)
            .frame(width: size, height: size)
            .background(tint.opacity(0.16), in: RoundedRectangle(cornerRadius: size * 0.3, style: .continuous))
            .accessibilityHidden(true)
    }
}

struct EntryRow: View {
    @EnvironmentObject private var app: AppModel
    let row: TransactionDetailRow
    var showDate = false

    private var details: String {
        var parts: [String] = []
        if row.type == .transfer {
            parts.append("\(row.accountName) to \(row.transferAccountName ?? "another account")")
        } else if let category = row.categoryName, category != row.title {
            parts.append(category)
        }
        if showDate { parts.append(Dates.shared.relative(day: row.dateEpochDay)) }
        if let trip = row.tripTag, !trip.isEmpty { parts.append(trip) }
        if let payer = row.tripPaidBy, !payer.isEmpty {
            parts.append("\(payer) paid")
        } else if let people = row.tripSplitWith, !people.isEmpty {
            parts.append("Split with \(people.replacingOccurrences(of: ",", with: ", "))")
        }
        return parts.joined(separator: " · ")
    }

    private var tint: Color {
        if row.type == .income { return .received }
        return row.type == .transfer ? .moved : .primary
    }

    var body: some View {
        Button { app.edit(row) } label: {
            HStack(spacing: 12) {
                CategoryBadge(iconKey: row.type == .transfer ? "wallet" : row.categoryIconKey, color: row.categoryColorHex?.int64Value)
                VStack(alignment: .leading, spacing: 2) {
                    Text(row.title).font(.body.weight(.medium)).foregroundStyle(.primary).lineLimit(1)
                    if !details.isEmpty {
                        Text(details).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                    }
                }
                Spacer(minLength: 8)
                Text(app.money(row.amountMinor, row.currency, plus: row.type == .income))
                    .font(.body.monospacedDigit())
                    .foregroundStyle(tint)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
            Button("Delete", systemImage: "trash") { app.deleting = row }.tint(.red)
        }
        .accessibilityElement(children: .combine)
        .accessibilityHint("Opens the entry")
    }
}

struct DaySection: View {
    @EnvironmentObject private var app: AppModel
    let group: DayGroup

    var body: some View {
        Section {
            ForEach(group.rows) { EntryRow(row: $0) }
        } header: {
            HStack {
                Text(group.title)
                Spacer()
                Text(app.money(group.netMinor, plus: true)).monospacedDigit()
            }
            .textCase(nil)
        }
    }
}

/// A list on the theme's background with the theme's cards.
struct ThemedList<Content: View>: View {
    @Environment(\.palette) private var palette
    var plainBackground = true
    @ViewBuilder let content: Content

    var body: some View {
        List { Group { content }.listRowBackground(palette.card) }
            .textCase(nil)
            .scrollContentBackground(.hidden)
            .background { if plainBackground { palette.background.ignoresSafeArea() } }
    }
}

struct ThemedForm<Content: View>: View {
    @Environment(\.palette) private var palette
    @ViewBuilder let content: Content

    var body: some View {
        Form { Group { content }.listRowBackground(palette.card) }
            .textCase(nil)
            .scrollContentBackground(.hidden)
            .background(palette.background)
    }
}

/// A typed amount. Accepts sums such as 120+45.
struct AmountField: View {
    let label: String
    let currency: String
    @Binding var text: String

    var body: some View {
        LabeledContent(label) {
            HStack(spacing: 4) {
                Text(Money.shared.symbol(currency: currency)).foregroundStyle(.secondary)
                TextField("0", text: $text)
                    .keyboardType(.decimalPad)
                    .multilineTextAlignment(.trailing)
                    .monospacedDigit()
                    .accessibilityLabel(label)
            }
        }
    }
}

/// A date picker that reads and writes the database's day numbers.
struct DayPicker: View {
    let label: String
    @Binding var day: Int64

    var body: some View {
        DatePicker(label, selection: Binding(get: { Date(epochDay: day) }, set: { day = $0.epochDay }), displayedComponents: .date)
    }
}

/// A date that can be left out.
struct OptionalDayPicker: View {
    let label: String
    let fallback: Int64
    @Binding var day: Int64?

    var body: some View {
        Toggle(label, isOn: Binding(get: { day != nil }, set: { day = $0 ? fallback : nil }))
        if day != nil {
            DayPicker(label: "Date", day: Binding(get: { day ?? fallback }, set: { day = $0 }))
        }
    }
}

struct CurrencyPicker: View {
    var label = "Currency"
    @Binding var currency: String

    var body: some View {
        Picker(label, selection: $currency) {
            ForEach(Array(Set(Currencies.shared.all + [currency])).sorted(), id: \.self) { Text($0).tag($0) }
        }
    }
}

struct EmptyNote: View {
    let title: String
    let symbol: String
    var detail = ""

    var body: some View {
        ContentUnavailableView(title, systemImage: symbol, description: detail.isEmpty ? nil : Text(detail))
    }
}

struct ProgressLine: View {
    let value: Double
    var tint: Color

    var body: some View {
        GeometryReader { space in
            ZStack(alignment: .leading) {
                Capsule().fill(tint.opacity(0.18))
                Capsule().fill(tint).frame(width: space.size.width * min(max(value, 0), 1))
            }
        }
        .frame(height: 8)
        .accessibilityHidden(true)
    }
}

struct Stat: View {
    let label: String
    let value: String
    var tint: Color = .primary

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.headline.monospacedDigit()).foregroundStyle(tint).lineLimit(1).minimumScaleFactor(0.6)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

/// Cancel and Save buttons for an editing sheet. Stays open when saving fails.
struct EditorBar: ViewModifier {
    @Environment(\.dismiss) private var dismiss
    let title: String
    let canSave: Bool
    let saveLabel: String
    let save: () async -> Bool
    @State private var saving = false

    func body(content: Content) -> some View {
        content
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .interactiveDismissDisabled(saving)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button(saveLabel) {
                        saving = true
                        Task {
                            let saved = await save()
                            saving = false
                            if saved { dismiss() }
                        }
                    }
                    .disabled(!canSave || saving)
                }
            }
    }
}

extension View {
    func editor(_ title: String, canSave: Bool, saveLabel: String = "Save", save: @escaping () async -> Bool) -> some View {
        modifier(EditorBar(title: title, canSave: canSave, saveLabel: saveLabel, save: save))
    }
}

/// Chips that wrap onto more lines.
struct Flow: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(width: proposal.width ?? .infinity, subviews: subviews)
        return CGSize(width: proposal.width ?? rows.width, height: rows.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let rows = arrange(width: bounds.width, subviews: subviews)
        for (index, point) in rows.points.enumerated() {
            subviews[index].place(at: CGPoint(x: bounds.minX + point.x, y: bounds.minY + point.y), proposal: .unspecified)
        }
    }

    private func arrange(width: CGFloat, subviews: Subviews) -> (points: [CGPoint], width: CGFloat, height: CGFloat) {
        var points: [CGPoint] = []
        var x: CGFloat = 0, y: CGFloat = 0, line: CGFloat = 0, widest: CGFloat = 0
        for view in subviews {
            let size = view.sizeThatFits(.unspecified)
            if x > 0 && x + size.width > width {
                x = 0
                y += line + spacing
                line = 0
            }
            points.append(CGPoint(x: x, y: y))
            x += size.width + spacing
            line = max(line, size.height)
            widest = max(widest, x - spacing)
        }
        return (points, widest, y + line)
    }
}

struct Chip: View {
    @Environment(\.palette) private var palette
    let text: String
    var symbol: String?
    var on = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 5) {
                if let symbol { Image(systemName: symbol) }
                Text(text).lineLimit(1)
            }
            .font(.subheadline.weight(.medium))
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .foregroundStyle(on ? palette.primary : .primary)
            .background(on ? palette.container.opacity(0.7) : Color.primary.opacity(0.07), in: Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}
