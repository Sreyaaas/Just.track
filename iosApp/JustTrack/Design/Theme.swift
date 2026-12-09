import SwiftUI

/// One light or dark set of colours: primary, its container, secondary, background and card.
struct Palette: Equatable {
    let primary: Color
    let container: Color
    let secondary: Color
    let background: Color
    let card: Color

    init(_ primary: UInt32, _ container: UInt32, _ secondary: UInt32, _ background: UInt32, _ card: UInt32) {
        self.primary = Color(rgb: primary)
        self.container = Color(rgb: container)
        self.secondary = Color(rgb: secondary)
        self.background = Color(rgb: background)
        self.card = Color(rgb: card)
    }
}

/// The same themes as Android, with the same ids. Colours come from Color.kt.
struct ThemeStyle: Identifiable {
    let id: String
    let name: String
    let light: Palette
    let dark: Palette

    func palette(_ scheme: ColorScheme) -> Palette { scheme == .dark ? dark : light }

    static func named(_ id: String) -> ThemeStyle { all.first { $0.id == id } ?? all[0] }

    static let all: [ThemeStyle] = [
        ThemeStyle(id: "JUST_TRACK_CORE", name: "just.track Core",
                   light: Palette(0x1F8A5B, 0xD2F5E3, 0x3E6373, 0xF6F8F7, 0xFFFFFF),
                   dark: Palette(0x66D99F, 0x0E5336, 0xA7CBE0, 0x111514, 0x1D2320)),
        ThemeStyle(id: "AMOLED_BLACK", name: "AMOLED Black",
                   light: Palette(0x0F8B5D, 0xCFF7E3, 0x00678D, 0xF5F7F8, 0xFFFFFF),
                   dark: Palette(0x4CE5A5, 0x093B25, 0x7FD4FF, 0x000000, 0x121518)),
        ThemeStyle(id: "MIDNIGHT_INDIGO", name: "Midnight Indigo",
                   light: Palette(0x4355B9, 0xDEE0FF, 0x5B5D72, 0xF9F8FF, 0xFFFFFF),
                   dark: Palette(0xBAC3FF, 0x293CA0, 0xC4C5DD, 0x0E101C, 0x1C1F30)),
        ThemeStyle(id: "FOREST_MINT", name: "Forest Mint",
                   light: Palette(0x146C4D, 0xA5F2CE, 0x4D6357, 0xF5FBF6, 0xFFFFFF),
                   dark: Palette(0x89D5B2, 0x005138, 0xB3CCBE, 0x0E1511, 0x1B231E)),
        ThemeStyle(id: "SUNSET_AMBER", name: "Sunset Amber",
                   light: Palette(0xB24B1D, 0xFFDBD0, 0x77574B, 0xFFF8F6, 0xFFFFFF),
                   dark: Palette(0xFFB599, 0x8C330B, 0xE7BDB0, 0x1A110E, 0x271D1A)),
        ThemeStyle(id: "OCEAN_TEAL", name: "Ocean Teal",
                   light: Palette(0x006A67, 0x9CF1ED, 0x4A6362, 0xF4FBFA, 0xFFFFFF),
                   dark: Palette(0x80D5D1, 0x00504D, 0xB0CCCA, 0x0E1515, 0x1A2222)),
        ThemeStyle(id: "ROSE_QUARTZ", name: "Rose Quartz",
                   light: Palette(0x9C4166, 0xFFD9E4, 0x745660, 0xFFF8F8, 0xFFFFFF),
                   dark: Palette(0xFFB0CB, 0x7E294E, 0xE3BDC8, 0x191114, 0x261D20)),
        ThemeStyle(id: "CYBER_LAVENDER", name: "Cyber Lavender",
                   light: Palette(0x6847C0, 0xE9DDFF, 0x615B71, 0xFEF7FF, 0xFFFFFF),
                   dark: Palette(0xD0BCFF, 0x502EA7, 0xCBC2DB, 0x12101A, 0x201D2B)),
        ThemeStyle(id: "WARM_ESPRESSO", name: "Warm Espresso",
                   light: Palette(0x7A563C, 0xFFDCC4, 0x6F5B4E, 0xFFF8F4, 0xFFFFFF),
                   dark: Palette(0xEDBC9B, 0x5F3F27, 0xDCC3B3, 0x16110E, 0x241E1A)),
        ThemeStyle(id: "NORDIC_FROST", name: "Nordic Frost",
                   light: Palette(0x196584, 0xC3E8FF, 0x4E616D, 0xF6FAFE, 0xFFFFFF),
                   dark: Palette(0x90CDF4, 0x004C69, 0xB5C9D7, 0x0E1418, 0x1C2226)),
        ThemeStyle(id: "GOLD_OBSIDIAN", name: "Gold & Obsidian",
                   light: Palette(0x8C6D00, 0xFFE086, 0x6B5D3F, 0xFFFBF2, 0xFFFFFF),
                   dark: Palette(0xF2C94C, 0x5A4500, 0xD7C5A0, 0x0B0B0D, 0x1B1B20)),
        ThemeStyle(id: "CHERRY_BLOSSOM", name: "Cherry Blossom",
                   light: Palette(0xA8325A, 0xFFD9E2, 0x74565F, 0xFFF8F8, 0xFFFFFF),
                   dark: Palette(0xFFB1C6, 0x881A44, 0xE3BDC6, 0x191113, 0x261D1F)),
        ThemeStyle(id: "GRAPHITE_MONO", name: "Graphite",
                   light: Palette(0x2B5BD7, 0xDCE3F5, 0x5B5E66, 0xF8F8F9, 0xFFFFFF),
                   dark: Palette(0x9DB7FF, 0x26324F, 0xC4C6CE, 0x121314, 0x1E1F21)),
        ThemeStyle(id: "TROPICAL_LIME", name: "Tropical Lime",
                   light: Palette(0x4C6700, 0xC6F06A, 0x00696B, 0xF9FBEF, 0xFFFFFF),
                   dark: Palette(0xABD451, 0x384E00, 0x80D4D2, 0x0F140F, 0x1B211A)),
        ThemeStyle(id: "ROYAL_PLUM", name: "Royal Plum",
                   light: Palette(0x6E3A7E, 0xF7D8FF, 0x8A6A00, 0xFFF7FD, 0xFFFFFF),
                   dark: Palette(0xE6B4F5, 0x5C2D6B, 0xE9C349, 0x171218, 0x241E24)),
    ]
}

enum Appearance: String, CaseIterable, Identifiable {
    case system = "SYSTEM", light = "LIGHT", dark = "DARK"
    var id: String { rawValue }
    var label: String { rawValue.capitalized }
    var scheme: ColorScheme? {
        switch self {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}

extension Color {
    init(rgb: UInt32) {
        self.init(
            red: Double((rgb >> 16) & 0xFF) / 255,
            green: Double((rgb >> 8) & 0xFF) / 255,
            blue: Double(rgb & 0xFF) / 255
        )
    }

    /// Colours are stored in the database as 0xAARRGGBB.
    init(stored: Int64) { self.init(rgb: UInt32(truncatingIfNeeded: stored & 0xFFFFFF)) }

    static let spent = Color(light: 0xDB4747, dark: 0xFF7A7A)
    static let received = Color(light: 0x1F9D5A, dark: 0x56DF99)
    static let moved = Color(light: 0x286BE0, dark: 0x79B4FF)

    private init(light: UInt32, dark: UInt32) {
        self.init(uiColor: UIColor { $0.userInterfaceStyle == .dark ? UIColor(Color(rgb: dark)) : UIColor(Color(rgb: light)) })
    }
}

private struct PaletteKey: EnvironmentKey {
    static let defaultValue = ThemeStyle.all[0].light
}

extension EnvironmentValues {
    var palette: Palette {
        get { self[PaletteKey.self] }
        set { self[PaletteKey.self] = newValue }
    }
}

/// Applies the chosen theme and appearance to everything inside.
struct Themed<Content: View>: View {
    @EnvironmentObject private var prefs: Prefs
    @Environment(\.colorScheme) private var scheme
    @ViewBuilder let content: Content

    var body: some View {
        let palette = ThemeStyle.named(prefs.theme).palette(scheme)
        content
            .environment(\.palette, palette)
            .tint(palette.primary)
    }
}
