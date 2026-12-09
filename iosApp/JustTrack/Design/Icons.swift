import SwiftUI

/// Android's icon keys, each drawn with the closest SF Symbol.
enum CategoryIcons {
    struct Option: Identifiable {
        let id: String
        let label: String
        let symbol: String
    }

    private static let table: [(String, String, String)] = [
        ("food", "Food", "fork.knife"),
        ("fastfood", "Fast food", "takeoutbag.and.cup.and.straw.fill"),
        ("pizza", "Pizza", "fork.knife.circle.fill"),
        ("ramen", "Ramen", "fork.knife.circle"),
        ("bakery", "Bakery", "oven.fill"),
        ("coffee", "Coffee", "cup.and.saucer.fill"),
        ("icecream", "Dessert", "birthday.cake"),
        ("cake", "Cake", "birthday.cake.fill"),
        ("delivery", "Delivery", "box.truck.fill"),
        ("drinks", "Drinks", "wineglass.fill"),
        ("grocery", "Grocery", "basket.fill"),
        ("cart", "Mart", "cart.fill"),
        ("eggs", "Eggs", "oval.portrait.fill"),
        ("transport", "Transport", "tram.fill"),
        ("petrol", "Petrol", "fuelpump.fill"),
        ("ev", "EV charge", "bolt.car.fill"),
        ("car", "Car", "car.fill"),
        ("taxi", "Taxi", "car.side.fill"),
        ("bike", "Bike", "scooter"),
        ("cycle", "Cycling", "bicycle"),
        ("bus", "Bus", "bus.fill"),
        ("trip", "Trip", "airplane.departure"),
        ("luggage", "Luggage", "suitcase.fill"),
        ("hotel", "Hotel", "bed.double.fill"),
        ("beach", "Beach", "beach.umbrella.fill"),
        ("friends", "Friends", "person.2.fill"),
        ("person", "Person", "person.fill"),
        ("family", "Family", "person.3.fill"),
        ("charity", "Charity", "hands.sparkles.fill"),
        ("shopping", "Shop", "bag.fill"),
        ("clothes", "Clothes", "tshirt.fill"),
        ("gifts", "Gifts", "gift.fill"),
        ("party", "Party", "party.popper.fill"),
        ("salon", "Grooming", "comb.fill"),
        ("smoke", "Smoking", "smoke.fill"),
        ("pets", "Pets", "pawprint.fill"),
        ("heart", "Heart", "heart.fill"),
        ("entertainment", "Fun", "film.fill"),
        ("games", "Games", "gamecontroller.fill"),
        ("gamepad", "Arcade", "arcade.stick.console.fill"),
        ("music", "Music", "music.note"),
        ("headphones", "Audio", "headphones"),
        ("art", "Creative", "paintpalette.fill"),
        ("camera", "Photo", "camera.fill"),
        ("subs", "Subs", "play.rectangle.fill"),
        ("tech", "Tech", "desktopcomputer"),
        ("phone", "Phone", "iphone"),
        ("devices", "Gadgets", "laptopcomputer.and.iphone"),
        ("cloud", "Cloud", "cloud.fill"),
        ("wifi", "Internet", "wifi"),
        ("house", "House", "house.fill"),
        ("apartment", "Rent", "building.2.fill"),
        ("bills", "Bills", "doc.text.fill"),
        ("bolt", "Power", "bolt.fill"),
        ("water", "Water", "drop.fill"),
        ("toiletry", "Toiletry", "shower.fill"),
        ("cleaning", "Clean", "bubbles.and.sparkles.fill"),
        ("laundry", "Laundry", "washer.fill"),
        ("repair", "Repairs", "wrench.and.screwdriver.fill"),
        ("alerts", "Alerts", "bell.badge.fill"),
        ("health", "Health", "cross.case.fill"),
        ("pharmacy", "Medicine", "pills.fill"),
        ("sports", "Sports", "soccerball"),
        ("gym", "Fitness", "dumbbell.fill"),
        ("yoga", "Wellness", "figure.mind.and.body"),
        ("sleep", "Sleep", "moon.zzz.fill"),
        ("books", "Books", "book.fill"),
        ("school", "College", "graduationcap.fill"),
        ("work", "Work", "briefcase.fill"),
        ("savings", "Savings", "banknote"),
        ("invest", "Invest", "chart.line.uptrend.xyaxis"),
        ("receive", "Receive", "arrow.down.left"),
        ("bank", "Bank", "building.columns.fill"),
        ("wallet", "Wallet", "wallet.pass.fill"),
        ("card", "Card", "creditcard.fill"),
        ("cash", "Cash", "banknote.fill"),
        ("money", "Money", "dollarsign.circle.fill"),
        ("crypto", "Crypto", "bitcoinsign.circle.fill"),
        ("sparkles", "Bonus", "sparkles"),
        ("star", "Other", "star.fill"),
    ]

    static let options: [Option] = table.map { Option(id: $0.0, label: $0.1, symbol: $0.2) }

    private static let byKey = Dictionary(uniqueKeysWithValues: options.map { ($0.id, $0.symbol) })

    static func symbol(_ key: String?) -> String { key.flatMap { byKey[$0] } ?? "star.fill" }

    static let colors: [Int64] = [
        0xFF4CAF50, 0xFF2196F3, 0xFFFF9800, 0xFF9C27B0, 0xFF00BCD4, 0xFF795548, 0xFF3F51B5, 0xFFF44336,
        0xFF009688, 0xFFE91E63, 0xFFFFB300, 0xFF5C6BC0, 0xFF607D8B, 0xFF03A9F4, 0xFF8BC34A, 0xFF7E57C2,
    ]
}
