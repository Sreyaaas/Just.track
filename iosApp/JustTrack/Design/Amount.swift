import Foundation
import Shared

/// Typed amounts. The number pad gives a comma for decimals in many regions, while the shared
/// code reads a full stop, so both directions are converted here.
enum Amount {
    static func minor(_ text: String, decimalSeparator: String = Locale.current.decimalSeparator ?? ".") -> Int64 {
        var plain = text.replacingOccurrences(of: " ", with: "")
        if decimalSeparator == "," {
            plain = plain.replacingOccurrences(of: ".", with: "").replacingOccurrences(of: ",", with: ".")
        }
        return Money.shared.parseMinor(text: plain)
    }

    static func text(_ minor: Int64, decimalSeparator: String = Locale.current.decimalSeparator ?? ".") -> String {
        guard minor != 0 else { return "" }
        let plain = Money.shared.plain(minor: minor)
        return decimalSeparator == "," ? plain.replacingOccurrences(of: ".", with: ",") : plain
    }
}
