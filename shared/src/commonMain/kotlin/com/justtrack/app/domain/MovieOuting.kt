package com.justtrack.app.domain

/**
 * A trip to the cinema with friends: what was booked where, who came, and who owes you what.
 * You paid; each friend's share goes to Settle up like any split.
 */
object MovieOuting {
    /** Where it was booked. [hints] are words found in booking messages and links. */
    enum class Platform(val label: String, val hints: List<String>) {
        DISTRICT("District", listOf("district", "zomato district")),
        BOOKMYSHOW("BookMyShow", listOf("bookmyshow", "bms", "book my show")),
        PVR("PVR INOX", listOf("pvr", "inox")),
        CINEPOLIS("Cinépolis", listOf("cinepolis", "cinépolis")),
        PAYTM("Paytm", listOf("paytm")),
        COUNTER("At the counter", emptyList()),
    }

    const val ME = "Me"

    data class Plan(
        /** Friends who came; you're always there. */
        val friends: List<String>,
        val ticketsMinor: Long,
        val snacksMinor: Long = 0L,
        val feesMinor: Long = 0L,
        /** Who shared the snacks, [ME] included; empty means everyone. */
        val snackers: Set<String> = emptySet(),
        /** Friends you're treating: their part stays with you. */
        val treated: Set<String> = emptySet(),
    ) {
        val totalMinor: Long get() = ticketsMinor + snacksMinor + feesMinor
    }

    data class Split(val shares: Map<String, Long>, val mineMinor: Long) {
        val owedMinor: Long get() = shares.values.sum()
    }

    private fun clean(name: String) = name.replace(",", " ").replace(";", " ").replace("=", " ").trim().replace(Regex("\\s+"), " ")

    /**
     * Tickets and fees split evenly between everyone who came, snacks between whoever had them.
     * Paise that don't divide stay with you, so friends never owe a fraction more than their part.
     */
    fun split(plan: Plan): Split {
        val friends = plan.friends.map(::clean).filter { it.isNotEmpty() && !it.equals(ME, ignoreCase = true) }.distinctBy { it.lowercase() }
        val everyone = listOf(ME) + friends
        val parts = mutableMapOf<String, Long>().withDefault { 0L }
        fun spread(amount: Long, among: List<String>) {
            if (amount <= 0L || among.isEmpty()) return
            val each = amount / among.size
            among.forEach { parts[it] = parts.getValue(it) + each }
            parts[ME] = parts.getValue(ME) + (amount - each * among.size)
        }
        spread(plan.ticketsMinor.coerceAtLeast(0L), everyone)
        spread(plan.feesMinor.coerceAtLeast(0L), everyone)
        val snackers = plan.snackers.map(::clean)
            .mapNotNull { s -> everyone.firstOrNull { it.equals(s, ignoreCase = true) } }
            .distinct()
            .ifEmpty { everyone }
        spread(plan.snacksMinor.coerceAtLeast(0L), snackers)
        val treated = plan.treated.map { it.trim().lowercase() }.toSet()
        val shares = friends.filter { it.lowercase() !in treated }.associateWith { parts.getValue(it) }.filterValues { it > 0L }
        return Split(shares, plan.totalMinor.coerceAtLeast(0L) - shares.values.sum())
    }

    /** "🎬 Dune: Part Two · PVR Orion · 3 seats", the entry's note. */
    fun note(title: String, theatre: String, seats: Int): String =
        listOfNotNull("🎬 ${title.trim()}", theatre.trim().ifBlank { null }, if (seats > 1) "$seats seats" else null).joinToString(" · ")

    /** What a booking confirmation says, as far as it can be read. Anything not found is left empty. */
    data class Booking(
        val platform: Platform? = null,
        val theatre: String = "",
        val seats: Int = 0,
        val ticketsMinor: Long = 0L,
        val feesMinor: Long = 0L,
        val snacksMinor: Long = 0L,
        val totalMinor: Long = 0L,
    )

    private val money = """(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)"""
    private val ticketLine = Regex("""(?:ticket|seat)s?(?:\s*\(\d+\))?(?:\s*(?:price|amount|cost|charges?))?[^\n₹]*?$money""", RegexOption.IGNORE_CASE)
    private val feeLine = Regex("""(?:convenience|booking|internet handling|handling|platform)\s*(?:fee|fees|charges?)[^\n₹]*?$money""", RegexOption.IGNORE_CASE)
    private val snackLine = Regex("""(?:f\s*&\s*b|food(?: and| &) beverages?|food|snacks?|beverages?|popcorn|combo)[^\n₹]*?$money""", RegexOption.IGNORE_CASE)
    private val totalLine = Regex("""(?:grand total|total amount|amount paid|total paid|order total|total)[^\n₹]*?$money""", RegexOption.IGNORE_CASE)
    private val seatCount = Regex("""(\d{1,2})\s*(?:tickets?|seats?)\b|(?:tickets?|seats?)\s*[:x×]?\s*(\d{1,2})\b""", RegexOption.IGNORE_CASE)
    private val chains = Regex("""\b((?:PVR|INOX|Cin[eé]polis|Miraj|Carnival|Mukta A2|Movietime|Asian|Sathyam|SPI|Prasads|AMB)\b[^\n,:|]{0,40})""", RegexOption.IGNORE_CASE)

    private fun minor(match: MatchResult?): Long =
        match?.groupValues?.last { it.isNotEmpty() }?.replace(",", "")?.toDoubleOrNull()?.let { (it * 100).toLong() }?.coerceIn(0L, 10_000_000L) ?: 0L

    fun read(text: String): Booking {
        if (text.isBlank()) return Booking()
        val lower = text.lowercase()
        val platform = Platform.entries.firstOrNull { p -> p.hints.any { it in lower } }
        val total = minor(totalLine.findAll(text).lastOrNull())
        val fees = minor(feeLine.find(text))
        val snacks = minor(snackLine.find(text))
        // A line naming tickets but holding the total isn't the ticket price.
        val tickets = ticketLine.findAll(text).map(::minor).firstOrNull { it > 0L && it != total }
            ?: (total - fees - snacks).takeIf { total > 0L && it > 0L } ?: 0L
        val seats = seatCount.find(text)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toIntOrNull()?.coerceIn(0, 20) ?: 0
        val theatre = chains.find(text)?.value?.trim()?.trimEnd('.', '-', ' ').orEmpty().take(60)
        return Booking(platform, theatre, seats, tickets, fees, snacks, total)
    }
}
