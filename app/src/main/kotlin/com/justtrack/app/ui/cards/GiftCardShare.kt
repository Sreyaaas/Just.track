package com.justtrack.app.ui.cards

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.justtrack.app.domain.MoneyFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** Carries a gift card shared from another app into Cards & coupons. */
object CardsTarget {
    var incomingText by mutableStateOf<String?>(null)
}

/**
 * Structured gift-card fields stored cleanly in [com.justtrack.app.data.local.CardEntity.tip]
 * so zero database migration is needed, alphanumeric claim codes & 4–8+ digit PINs work on every
 * phone (even without a screen lock), and everything stays readable in backups.
 */
internal data class GiftCardDetails(
    val codeOrNumber: String = "",
    val pin: String = "",
    val note: String = "",
) {
    fun formatForStorage(): String = buildList {
        if (codeOrNumber.isNotBlank()) add("Number: ${codeOrNumber.trim()}")
        if (pin.isNotBlank()) add("PIN: ${pin.trim()}")
        if (note.isNotBlank()) add("Note: ${note.trim()}")
    }.joinToString("\n")

    companion object {
        private val NUMBER_LINE = Regex("""^(?:number|card(?:\s*number|\s*no\.?)?|code|claim\s*code|voucher(?:\s*code)?)\s*[:=]\s*(.+)$""", RegexOption.IGNORE_CASE)
        private val PIN_LINE = Regex("""^(?:pin|passcode|security\s*code)\s*[:=]\s*(.+)$""", RegexOption.IGNORE_CASE)
        private val NOTE_LINE = Regex("""^note\s*[:=]\s*(.+)$""", RegexOption.IGNORE_CASE)

        fun parse(raw: String): GiftCardDetails {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return GiftCardDetails()
            // Support both multi-line structured storage and older single-line "Code: X · PIN: Y" format.
            val parts = trimmed.split('\n', '·').map { it.trim() }.filter { it.isNotEmpty() }
            var codeOrNumber = ""
            var pin = ""
            val leftover = mutableListOf<String>()
            var matchedStructured = false
            for (part in parts) {
                val nm = NUMBER_LINE.matchEntire(part)
                val pm = PIN_LINE.matchEntire(part)
                val tm = NOTE_LINE.matchEntire(part)
                when {
                    nm != null -> { codeOrNumber = nm.groupValues[1].trim(); matchedStructured = true }
                    pm != null -> { pin = pm.groupValues[1].trim(); matchedStructured = true }
                    tm != null -> { leftover += tm.groupValues[1].trim(); matchedStructured = true }
                    else -> leftover += part
                }
            }
            if (!matchedStructured) return GiftCardDetails(note = trimmed)
            return GiftCardDetails(
                codeOrNumber = codeOrNumber,
                pin = pin,
                note = leftover.joinToString("\n"),
            )
        }
    }
}

internal data class ParsedGiftCard(
    val name: String = "Gift card",
    val amountMinor: Long? = null,
    val expiryEpochDay: Long? = null,
    val codeOrNumber: String = "",
    val pin: String = "",
    val words: String = "",
    val note: String = "",
)

private val GIFT_BRANDS = listOf(
    "Amazon Pay" to "amazon pay",
    "Amazon" to "amazon",
    "Flipkart" to "flipkart",
    "Myntra" to "myntra",
    "Swiggy" to "swiggy",
    "Zomato" to "zomato",
    "Nykaa" to "nykaa",
    "Croma" to "croma",
    "Zepto" to "zepto",
    "Blinkit" to "blinkit",
    "BigBasket" to "bigbasket",
    "BookMyShow" to "bookmyshow",
    "PVR INOX" to "pvr",
    "District" to "district",
    "Uber" to "uber",
    "Ola" to "ola",
    "Rapido" to "rapido",
    "Ajio" to "ajio",
    "Meesho" to "meesho",
    "Starbucks" to "starbucks",
    "Google Play" to "google play",
    "Apple" to "apple",
    "Steam" to "steam",
    "Netflix" to "netflix",
    "Spotify" to "spotify",
    "Domino's" to "domino",
    "KFC" to "kfc",
    "McDonald's" to "mcdonald",
    "Pizza Hut" to "pizza hut",
    "Decathlon" to "decathlon",
    "IKEA" to "ikea",
    "Lifestyle" to "lifestyle",
    "Westside" to "westside",
    "Pantaloons" to "pantaloons",
    "Shoppers Stop" to "shoppers stop",
    "Reliance Digital" to "reliance digital",
    "Tata CLiQ" to "tata cliq",
    "Tanishq" to "tanishq",
    "Titan" to "titan",
    "MakeMyTrip" to "makemytrip",
    "Cleartrip" to "cleartrip",
    "Yatra" to "yatra",
    "H&M" to "h&m",
    "Zara" to "zara",
    "Puma" to "puma",
    "Nike" to "nike",
    "Adidas" to "adidas",
    "Lenskart" to "lenskart",
    "Max" to "max fashion",
    "Paytm" to "paytm",
    "PhonePe" to "phonepe",
)

private val GIFT_HINT_REGEX = Regex(
    """\b(e-?gift\s*card|gift\s*card|gift\s*voucher|e-?voucher|egift|egv|card\s*pin|voucher\s*code|claim\s*code|redemption\s*code|gc\s*no)\b""",
    RegexOption.IGNORE_CASE,
)

private val AMOUNT_CURRENCY_REGEX = Regex(
    """(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:₹|rs\.?|inr)""",
    RegexOption.IGNORE_CASE,
)

private val AMOUNT_LABELED_REGEX = Regex(
    """(?:value|worth|amount|balance|denomination|price|amt)\s*[:=-]?\s*(?:₹|rs\.?|inr|\$)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
    RegexOption.IGNORE_CASE,
)

private val CARD_NUMBER_LABELED_REGEX = Regex(
    """(?:gift\s*card\s*(?:no\.?|number|#)|voucher\s*(?:no\.?|number|#)|egv\s*(?:no\.?|number|#)|card\s*(?:no\.?|number|#)|gc\s*(?:no\.?|number|#))[ \t]*[:#=-]?[ \t]*([A-Z0-9][A-Z0-9 -]{5,26}[A-Z0-9])""",
    RegexOption.IGNORE_CASE,
)

private val CODE_LABELED_REGEX = Regex(
    """(?:claim\s*code|gift\s*code|redemption\s*code|redeem\s*code|voucher\s*code|e-?voucher\s*code|code)[ \t]*[:#=-]?[ \t]*([A-Z0-9][A-Z0-9-]{4,28})""",
    RegexOption.IGNORE_CASE,
)

private val CARD_NUMBER_RAW_REGEX = Regex("""(?<![0-9])(?:\d{4}[ -]?){3,4}\d{0,4}(?![0-9])""")
private val DASHED_CODE_REGEX = Regex("""\b([A-Z0-9]{4}(?:-[A-Z0-9]{4,6}){1,3})\b""")
private val LONG_DIGIT_REGEX = Regex("""(?<![0-9])(\d{12,20})(?![0-9])""")

private val PIN_LABELED_REGEX = Regex(
    """(?:card\s*pin|gc\s*pin|egv\s*pin|voucher\s*pin|secret\s*pin|pin\s*code|security\s*code|passcode|pin)[ \t]*[:#=-]?[ \t]*([A-Z0-9]{3,12})\b""",
    RegexOption.IGNORE_CASE,
)

private val DATE_ISO_REGEX = Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""")
private val DATE_DMY_REGEX = Regex("""\b(\d{1,2})[/-](\d{1,2})[/-](\d{4})\b""")
private val DATE_D_MON_Y_REGEX = Regex("""\b(\d{1,2})\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*[\s,]+(\d{4})\b""", RegexOption.IGNORE_CASE)
private val DATE_MON_D_Y_REGEX = Regex("""\b(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+(\d{1,2})[\s,]+(\d{4})\b""", RegexOption.IGNORE_CASE)
private val DATE_MON_Y_REGEX = Regex("""\b(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*[\s,]+(\d{4})\b""", RegexOption.IGNORE_CASE)
private val DATE_MM_YY_REGEX = Regex("""(?:exp(?:iry|ires)?|valid\s*(?:thru|till|until)?)\s*[:=-]?\s*(\d{1,2})[/-](\d{2,4})\b""", RegexOption.IGNORE_CASE)
private val DATE_BARE_MM_YY_REGEX = Regex("""(?<![0-9/])(0?[1-9]|1[0-2])/(\d{2}|\d{4})(?![0-9/])""")

internal fun looksLikeGiftCard(text: String): Boolean {
    if (text.isBlank()) return false
    if (GIFT_HINT_REGEX.containsMatchIn(text)) return true
    val hasNumber = CARD_NUMBER_LABELED_REGEX.containsMatchIn(text) || LONG_DIGIT_REGEX.containsMatchIn(text) || DASHED_CODE_REGEX.containsMatchIn(text)
    val hasPin = PIN_LABELED_REGEX.containsMatchIn(text)
    return hasNumber && hasPin
}

internal fun formatGiftCardDisplay(value: String): String {
    val clean = value.trim()
    val onlyDigits = clean.filter { it in '0'..'9' }
    return if (onlyDigits.length in 12..20 && clean.all { it in '0'..'9' || it == ' ' || it == '-' }) {
        onlyDigits.chunked(4).joinToString(" ")
    } else {
        clean
    }
}

internal fun parseGiftCardText(raw: String, todayEpochDay: Long = LocalDate.now().toEpochDay()): ParsedGiftCard {
    val text = raw.trim()
    if (text.isBlank()) return ParsedGiftCard()
    val lower = text.lowercase(Locale.ROOT)
    val brand = GIFT_BRANDS.firstOrNull { (_, key) -> lower.contains(key) }
    val name = if (brand != null) "${brand.first} gift card" else "Gift card"
    val words = brand?.second.orEmpty().removeSuffix(" pay")

    val amountMinor = (AMOUNT_CURRENCY_REGEX.find(text)?.let { match ->
        match.groupValues[1].ifBlank { match.groupValues[2] }
    } ?: AMOUNT_LABELED_REGEX.find(text)?.groupValues?.getOrNull(1))
        ?.replace(",", "")
        ?.toBigDecimalOrNull()
        ?.movePointRight(2)
        ?.toLong()
        ?.takeIf { it > 0L }

    // 1. Labeled card number / EGV number / claim code
    val labeledNumber = CARD_NUMBER_LABELED_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()
        ?.replace(Regex("""\s+"""), " ")
        ?.trimEnd('-', ' ')
        ?.takeIf { it.length >= 6 }

    val labeledCode = CODE_LABELED_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()
        ?.takeIf { !it.equals("is", ignoreCase = true) && !it.equals("pin", ignoreCase = true) && it.length >= 5 }

    // 2. Fallback: raw 12–20 digit card number or dashed alphanumeric claim code
    val rawNumber = (CARD_NUMBER_RAW_REGEX.find(text)?.value ?: LONG_DIGIT_REGEX.find(text)?.value)
        ?.trim()
        ?.takeIf { it.filter { c -> c in '0'..'9' }.length in 12..20 }

    val rawDashedCode = DASHED_CODE_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()

    val codeOrNumber = when {
        !labeledNumber.isNullOrBlank() -> formatGiftCardDisplay(labeledNumber)
        !labeledCode.isNullOrBlank() -> labeledCode
        !rawDashedCode.isNullOrBlank() -> rawDashedCode
        !rawNumber.isNullOrBlank() -> formatGiftCardDisplay(rawNumber)
        else -> ""
    }

    // PIN (accepts 3–12 alphanumeric chars — handles 4-digit, 6-digit, and 8-digit gift card PINs!)
    var pin = PIN_LABELED_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    if (pin.isNotEmpty() && pin.equals(codeOrNumber.replace(" ", "").replace("-", ""), ignoreCase = true)) {
        pin = ""
    }

    // Keep any distinct second code in note (e.g., when a card has both a Card Number AND a Claim Code).
    val noteParts = buildList {
        if (!labeledNumber.isNullOrBlank() && !labeledCode.isNullOrBlank() &&
            !labeledCode.equals(labeledNumber.replace(" ", "").replace("-", ""), ignoreCase = true) &&
            !labeledCode.equals(pin, ignoreCase = true)
        ) {
            add("Code: $labeledCode")
        }
    }

    val expiryEpochDay = findExpiry(text, todayEpochDay)

    return ParsedGiftCard(
        name = name,
        amountMinor = amountMinor,
        expiryEpochDay = expiryEpochDay,
        codeOrNumber = codeOrNumber,
        pin = pin,
        words = words,
        note = noteParts.joinToString("\n"),
    )
}

private fun findExpiry(text: String, todayEpochDay: Long): Long? {
    val expiryLines = text.lines().filter {
        it.contains("expir", ignoreCase = true) ||
            it.contains("valid", ignoreCase = true) ||
            it.contains("use by", ignoreCase = true) ||
            it.contains("thru", ignoreCase = true)
    }
    val sources = expiryLines + listOf(text)
    for (src in sources) {
        val date = extractFullDate(src)
        if (date != null && date.toEpochDay() >= todayEpochDay - 365) return date.toEpochDay()
        DATE_MM_YY_REGEX.find(src)?.let { m ->
            val mm = m.groupValues[1].toIntOrNull() ?: return@let
            val rawYear = m.groupValues[2].toIntOrNull() ?: return@let
            val year = if (rawYear < 100) 2000 + rawYear else rawYear
            if (mm in 1..12 && year in 2020..2099) return YearMonth.of(year, mm).atEndOfMonth().toEpochDay()
        }
        DATE_MON_Y_REGEX.find(src)?.let { m ->
            val mm = monthIndex(m.groupValues[1]) ?: return@let
            val year = m.groupValues[2].toIntOrNull() ?: return@let
            if (year in 2020..2099) return YearMonth.of(year, mm).atEndOfMonth().toEpochDay()
        }
        if (src in expiryLines) {
            DATE_BARE_MM_YY_REGEX.find(src)?.let { m ->
                val mm = m.groupValues[1].toIntOrNull() ?: return@let
                val rawYear = m.groupValues[2].toIntOrNull() ?: return@let
                val year = if (rawYear < 100) 2000 + rawYear else rawYear
                if (mm in 1..12 && year in 2020..2099) return YearMonth.of(year, mm).atEndOfMonth().toEpochDay()
            }
        }
    }
    return null
}

private fun extractFullDate(text: String): LocalDate? {
    DATE_ISO_REGEX.find(text)?.let { m ->
        return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()
    }
    DATE_DMY_REGEX.find(text)?.let { m ->
        return runCatching { LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt()) }.getOrNull()
    }
    DATE_D_MON_Y_REGEX.find(text)?.let { m ->
        val month = monthIndex(m.groupValues[2]) ?: return@let
        return runCatching { LocalDate.of(m.groupValues[3].toInt(), month, m.groupValues[1].toInt()) }.getOrNull()
    }
    DATE_MON_D_Y_REGEX.find(text)?.let { m ->
        val month = monthIndex(m.groupValues[1]) ?: return@let
        return runCatching { LocalDate.of(m.groupValues[3].toInt(), month, m.groupValues[2].toInt()) }.getOrNull()
    }
    return null
}

private fun monthIndex(raw: String): Int? = when (raw.lowercase(Locale.ROOT).take(3)) {
    "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4
    "may" -> 5; "jun" -> 6; "jul" -> 7; "aug" -> 8
    "sep" -> 9; "oct" -> 10; "nov" -> 11; "dec" -> 12
    else -> null
}

internal fun formatDraftAmount(minor: Long?): String =
    if (minor != null && minor > 0L) MoneyFormat.formatPlainNumber(minor) else ""
