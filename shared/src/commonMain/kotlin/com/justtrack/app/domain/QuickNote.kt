package com.justtrack.app.domain

import kotlin.math.roundToLong

/** Reads "chai 20" or "auto 60, dinner 240" typed into a notification. */
object QuickNote {
    data class Item(val name: String, val amountMinor: Long)

    // A comma then a space, or a comma straight into a word ("chai 20,auto 60"); "1,000" and "1,00,000" stay numbers.
    private val between = Regex(""",\s+|,(?=[^\d\s])|;|\n""")
    private val amount = Regex("""^(?:₹|rs\.?|inr)?(\d[\d,]*(?:\.\d{1,2})?)(k)?(?:/-)?$""", RegexOption.IGNORE_CASE)
    private val currencyWord = Regex("""^(?:₹|rs\.?|inr|rupees?)$""", RegexOption.IGNORE_CASE)

    /** Every item in [text], or nothing at all when any part has no amount, so half a note is never logged. */
    fun parse(text: String): List<Item> {
        val parts = text.split(between).map { it.trim() }.filter { it.isNotEmpty() }
        val items = parts.map { item(it) ?: return emptyList() }
        return items
    }

    private fun item(part: String): Item? {
        val words = part.split(Regex("\\s+")).filterNot { currencyWord.matches(it) }
        // "2 chai 40" is two chais for 40: the last number is the price.
        val at = words.indexOfLast { amount.matches(it) }
        if (at < 0) return null
        val match = amount.matchEntire(words[at])!!
        val number = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val minor = (number * 100 * if (match.groupValues[2].isEmpty()) 1 else 1000).roundToLong()
        if (minor <= 0L || minor > MAX_MINOR) return null
        val name = words.filterIndexed { i, _ -> i != at }.joinToString(" ").trim(' ', '-', ':', '=')
        return Item(name.take(80), minor)
    }

    private const val MAX_MINOR = 100_000_000_00L
}
