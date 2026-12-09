import Foundation

enum Money {
    private static let formatters = NSCache<NSString, NumberFormatter>()

    /// Formats paise or cents as "₹1,234" (decimals only when there are any).
    static func format(_ minor: Int64, currency: String) -> String {
        let key = currency as NSString
        let formatter: NumberFormatter
        if let cached = formatters.object(forKey: key) {
            formatter = cached
        } else {
            formatter = NumberFormatter()
            formatter.numberStyle = .currency
            formatter.currencyCode = currency
            formatter.locale = currency == "INR" ? Locale(identifier: "en_IN") : .current
            formatters.setObject(formatter, forKey: key)
        }
        let value = Double(minor) / 100.0
        formatter.maximumFractionDigits = minor % 100 == 0 ? 0 : 2
        formatter.minimumFractionDigits = formatter.maximumFractionDigits
        return formatter.string(from: NSNumber(value: value)) ?? "\(value)"
    }

    /// "120.50" → 12050. Nil when it isn't a positive amount.
    static func parse(_ text: String) -> Int64? {
        let clean = text.replacingOccurrences(of: ",", with: "").trimmingCharacters(in: .whitespaces)
        guard let value = Decimal(string: clean), value > 0 else { return nil }
        var minor = value * 100
        var rounded = Decimal()
        NSDecimalRound(&rounded, &minor, 0, .plain)
        return NSDecimalNumber(decimal: rounded).int64Value
    }
}
