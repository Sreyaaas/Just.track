package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate

/** Ways to afford something, worked out from what you actually spend. */
object WishlistHints {
    enum class Kind { SKIP, CUT, SPARE, SAVE }

    /** [title] stands on its own; [detail] says where the numbers come from. */
    data class Hint(val kind: Kind, val title: String, val detail: String, val days: Int)

    internal data class Treat(val name: String, val eachMinor: Long, val timesPerDay: Double)

    /** [food] is only ever trimmed by a quarter: nobody should be told to eat half as much. */
    internal data class Category(val name: String, val perWeekMinor: Long, val food: Boolean)

    /** What [learn] found out, ready to be asked about any price. */
    class Habits internal constructor(
        private val today: LocalDate,
        private val currency: String,
        private val treats: List<Treat>,
        private val categories: List<Category>,
        private val sparePerMonthMinor: Long,
        private val perDayMinor: Long,
    ) {
        /** The most doable first. Empty when there's no price, or it's in another currency. */
        fun hints(priceMinor: Long, priceCurrency: String = currency, masked: Boolean = false): List<Hint> {
            if (priceMinor <= 0L || !priceCurrency.equals(currency, ignoreCase = true)) return emptyList()
            fun money(minor: Long) = MoneyFormat.format(minor, currency, masked = masked)

            val skips = treats.mapNotNull { treat ->
                val times = ceilDiv(priceMinor, treat.eachMinor)
                val days = ceil(times / treat.timesPerDay).toInt()
                if (times !in 2..MAX_SKIPS || days > MAX_HABIT_DAYS) return@mapNotNull null
                Hint(
                    Kind.SKIP,
                    "Skip ${treat.name} $times times and it's yours",
                    "${money(treat.eachMinor)} each. At your usual pace that takes ${span(days)}.",
                    days,
                )
            }
            val cuts = categories.mapNotNull { category ->
                val saved = category.perWeekMinor / if (category.food) 4 else 2
                if (saved <= 0L) return@mapNotNull null
                val days = ceilDiv(priceMinor * 7, saved).toInt()
                if (days !in 7..MAX_HABIT_DAYS) return@mapNotNull null
                Hint(
                    Kind.CUT,
                    if (category.food) "Spend a quarter less on ${category.name} for ${span(days)} and it's yours"
                    else "Cut ${category.name} in half for ${span(days)} and it's yours",
                    "You spend about ${money(roundTo(category.perWeekMinor, 1_000))} a week on it.",
                    days,
                )
            }
            val spare = if (sparePerMonthMinor <= 0L) null else {
                val days = ceilDiv(priceMinor * 30, sparePerMonthMinor).toInt()
                val kept = "You've been keeping about ${money(roundTo(sparePerMonthMinor, 10_000))} a month."
                when {
                    days > LONGEST_DAYS -> null
                    days <= 30 -> Hint(Kind.SPARE, "What you keep in a month covers it", kept, days)
                    else -> Hint(Kind.SPARE, "${span(days).replaceFirstChar { it.uppercase() }} of what you keep covers it", kept, days)
                }
            }
            val byType = listOf(skips, cuts).map { list -> list.sortedBy { it.days } }
            // Take turns, so the list isn't five versions of the same idea.
            val mixed = (0 until PER_KIND).flatMap { i -> byType.mapNotNull { it.getOrNull(i) } }
            return mixed + listOfNotNull(spare ?: save(priceMinor, ::money))
        }

        /** The calmest of them, for under a price: when you'd have it by, with no talk of giving things up. */
        fun oneLine(priceMinor: Long, priceCurrency: String = currency, masked: Boolean = false): String? =
            hints(priceMinor, priceCurrency, masked).firstOrNull { it.kind == Kind.SPARE || it.kind == Kind.SAVE }?.title

        private fun save(priceMinor: Long, money: (Long) -> String): Hint? {
            // A quarter of a normal day's spending is about what can be put aside without noticing.
            val goal = listOf(14, 30, 60, 90, 180, 365).firstOrNull { priceMinor / it <= perDayMinor / 4 } ?: if (perDayMinor > 0L) return null else 60
            val perDay = ceilDiv(priceMinor, goal.toLong()).let { ceilDiv(it, 500) * 500 }
            val days = ceilDiv(priceMinor, perDay).toInt()
            return Hint(
                Kind.SAVE,
                "Put aside ${money(perDay)} a day and it's yours by ${DateText.dayMonth(today.plusDays(days.toLong()))}",
                "That's ${span(days)}.",
                days,
            )
        }
    }

    /** Learns from the last 60 days of your own spending. [monthlyIncomeMinor] fills in when income isn't logged. */
    fun learn(rows: List<TransactionDetailRow>, today: LocalDate, currency: String, monthlyIncomeMinor: Long = 0L): Habits {
        val end = today.toEpochDay()
        val mine = rows.filter { it.currency.equals(currency, ignoreCase = true) && it.dateEpochDay <= end && it.amountMinor > 0L }
        val firstDay = mine.minOfOrNull { it.dateEpochDay } ?: end
        val span = minOf(LOOKBACK_DAYS, end - firstDay + 1)
        val recent = mine.filter { it.type == TransactionType.EXPENSE && it.dateEpochDay > end - LOOKBACK_DAYS }
        val everyday = recent.filter {
            it.tripTag.isNullOrBlank() && it.tripPaidBy.isNullOrBlank() && it.tripSplitWith.isNullOrBlank() &&
                !needed(it.categoryName) && !needed(it.description)
        }
        val enough = span >= MIN_DAYS
        val treats = if (!enough) emptyList() else everyday
            .filter { it.description.isNotBlank() }
            .groupBy { row -> treatIn(row.description)?.first ?: row.description.trim().lowercase() }
            .values
            .filter { group -> group.size >= MIN_TIMES && group.maxOf { it.dateEpochDay } > end - 30 }
            .map { group ->
                val amounts = group.map { it.amountMinor }.sorted()
                val latest = group.maxBy { it.createdAtMillis }.description.trim()
                Treat((treatIn(latest)?.second ?: latest).take(24), amounts[amounts.size / 2], group.size / span.toDouble())
            }
        val categories = if (!enough) emptyList() else everyday
            .filter { it.categoryName != null }
            .groupBy { it.categoryName!! }
            .filterValues { it.size >= MIN_TIMES }
            .map { (name, list) ->
                // One big purchase isn't a habit that can be halved.
                val amounts = list.map { it.amountMinor }.sorted()
                val usual = amounts[amounts.size / 2] * 4
                Category(name.trim().take(24), list.filter { it.amountMinor <= usual }.sumOf { it.amountMinor } * 7 / span, foodWords.containsMatchIn(name))
            }
        val perDay = if (enough) everyday.sumOf { it.amountMinor } / span else 0L
        return Habits(today, currency, treats, categories, spare(mine, today, monthlyIncomeMinor), perDay)
    }

    /** What's left over in a usual month: the middle one of the last three full months, so one odd month doesn't decide. */
    private fun spare(mine: List<TransactionDetailRow>, today: LocalDate, monthlyIncomeMinor: Long): Long {
        val kept = (1L..3L).mapNotNull { back ->
            val month = yearMonthOf(today).minusMonths(back)
            val rows = mine.filter { it.dateEpochDay in month.atDay(1).toEpochDay()..month.atEndOfMonth().toEpochDay() }
            val spent = rows.filter { it.type == TransactionType.EXPENSE }.sumOf { it.mySpendMinor }
            val income = rows.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }.takeIf { it > 0L } ?: monthlyIncomeMinor
            if (spent <= 0L || income <= 0L) null else income - spent
        }.sorted()
        return if (kept.size < 2) 0L else kept[(kept.size - 1) / 2]
    }

    private val foodWords = Regex("\\b(food|eat|dining|restaurant|canteen|mess)", RegexOption.IGNORE_CASE)

    /** The same treat under different names: "Biriyani" and "Cool Land briyani + coke" are one habit. */
    private val treatWords = listOf(
        "b[iu]?r+[iy]+[iy]?ani", "shawa?rma", "pizzas?", "burgers?", "momos?", "fried rice", "noodles", "manchurian", "rolls?",
        "ice ?creams?", "milkshakes?", "juice", "coffee", "chai", "tea", "coke", "pepsi", "chips", "chocolates?", "cakes?",
        "cigarettes?", "beers?", "swiggy", "zomato",
    ).map { Regex("\\b(?:$it)\\b", RegexOption.IGNORE_CASE) }

    /** Which treat a note is about, and how it was written. */
    private fun treatIn(note: String): Pair<String, String>? =
        treatWords.firstNotNullOfOrNull { word -> word.find(note)?.let { word.pattern to it.value } }

    private val neededWords = listOf(
        "breakfast", "lunch", "dinner", "meal", "water", "medic", "doctor", "hospital", "health", "pharma", "tablet", "grocer", "milk",
        "school", "college", "fee", "book", "exam", "petrol", "fuel", "diesel", "metro", "bus", "train", "transport", "recharge", "electric", "bill",
        "loan", "lend", "friend", "invest", "sip", "tax", "donat", "famil", "mom", "dad", "gift",
    )

    /** Things nobody should be told to skip. Matches the start of a word, so "sip" isn't found in "gossip". */
    private fun needed(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        if (SpendAnalysisHelper.isFixedCategoryName(text)) return true
        val words = text.lowercase().split(Regex("[^\\p{L}]+"))
        return words.any { word -> neededWords.any { word.startsWith(it) } }
    }

    private fun span(days: Int): String = when {
        days <= 1 -> "a day"
        days < 14 -> "$days days"
        days < 56 -> "${(days / 7.0).roundToInt()} weeks"
        else -> "${(days / 30.0).roundToInt()} months"
    }

    private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b

    private fun roundTo(minor: Long, step: Long): Long = if (minor < step) minor else (minor + step / 2) / step * step

    private const val LOOKBACK_DAYS = 60L
    private const val MIN_DAYS = 14L
    private const val MIN_TIMES = 4
    private const val MAX_SKIPS = 8L
    private const val MAX_HABIT_DAYS = 92
    private const val LONGEST_DAYS = 365
    private const val PER_KIND = 1
}
