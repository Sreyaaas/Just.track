package com.justtrack.app.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * Personal month insights built only from the user's own history:
 * - how each category compares with what they usually spend by this day of the month,
 * - where the month is likely to end,
 * - per-category monthly budgets (stored as a small string in preferences).
 */
object MonthInsights {

    /** One expense, already filtered by the caller (no trip expenses kept out of the budget). */
    data class Expense(
        val categoryId: Long?,
        val amountMinor: Long,
        val date: LocalDate,
        /** Rent, EMI, tuition and similar: paid on fixed days, so not compared or extrapolated. */
        val fixed: Boolean = false,
    )

    data class UpcomingBill(val amountMinor: Long, val fixed: Boolean)

    data class CategoryComparison(
        val categoryId: Long?,
        val spentMinor: Long,
        /** Median spend in this category by the same day in past months. */
        val usualMinor: Long,
    ) {
        val diffMinor: Long get() = spentMinor - usualMinor
    }

    data class Forecast(
        val spentSoFarMinor: Long,
        val projectedMinor: Long,
        /** Projection without fixed costs, for comparing with a budget that leaves rent out. */
        val projectedVariableMinor: Long,
        val expectedDayToDayMinor: Long,
        val expectedBillsMinor: Long,
        val usualMonthMinor: Long?,
        val daysLeft: Int,
        val historyMonths: Int,
    )

    private const val DEFAULT_HISTORY_MONTHS = 6

    /**
     * Past complete months to learn from: up to [maxMonths] before [today]'s month, never before the
     * month of the first expense (a partly tracked first month is skipped if it started after day 3).
     */
    fun historyMonths(expenses: List<Expense>, today: LocalDate, maxMonths: Int = DEFAULT_HISTORY_MONTHS): List<YearMonth> {
        val first = expenses.minOfOrNull { it.date } ?: return emptyList()
        val current = YearMonth.from(today)
        var earliest = YearMonth.from(first)
        if (first.dayOfMonth > 3) earliest = earliest.plusMonths(1)
        return (1..maxMonths)
            .map { current.minusMonths(it.toLong()) }
            .filter { !it.isBefore(earliest) }
    }

    /** Day of the month to compare up to: today's day, or the whole month on its last day. */
    private fun cutoffFor(month: YearMonth, today: LocalDate): Int {
        val current = YearMonth.from(today)
        return if (today.dayOfMonth >= current.lengthOfMonth()) {
            month.lengthOfMonth()
        } else {
            minOf(today.dayOfMonth, month.lengthOfMonth())
        }
    }

    fun median(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2L
    }

    /** Median of whole-month totals across the history months, or null with no history. */
    fun usualMonthTotal(expenses: List<Expense>, today: LocalDate, maxMonths: Int = DEFAULT_HISTORY_MONTHS): Long? {
        val months = historyMonths(expenses, today, maxMonths)
        if (months.isEmpty()) return null
        val byMonth = expenses.groupBy { YearMonth.from(it.date) }
        return median(months.map { m -> byMonth[m].orEmpty().sumOf { it.amountMinor } })
    }

    /**
     * Month-to-date spend per category next to the usual spend by the same day.
     * Fixed categories are left out. Returns an empty list with fewer than 2 months of history.
     */
    fun compareWithUsual(
        expenses: List<Expense>,
        today: LocalDate,
        maxMonths: Int = DEFAULT_HISTORY_MONTHS,
    ): List<CategoryComparison> {
        val months = historyMonths(expenses, today, maxMonths)
        if (months.size < 2) return emptyList()
        val current = YearMonth.from(today)
        val variable = expenses.filter { !it.fixed && !it.date.isAfter(today) }
        val byMonth = variable.groupBy { YearMonth.from(it.date) }

        val thisMonth = byMonth[current].orEmpty()
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }

        val pastByCategory = mutableMapOf<Long?, MutableList<Long>>()
        val categoryIds = (thisMonth.keys + months.flatMap { m -> byMonth[m].orEmpty().map { it.categoryId } }).toSet()
        months.forEach { m ->
            val cutoff = cutoffFor(m, today)
            val toDate = byMonth[m].orEmpty()
                .filter { it.date.dayOfMonth <= cutoff }
                .groupBy { it.categoryId }
                .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            categoryIds.forEach { id -> pastByCategory.getOrPut(id) { mutableListOf() }.add(toDate[id] ?: 0L) }
        }

        return categoryIds.map { id ->
            CategoryComparison(
                categoryId = id,
                spentMinor = thisMonth[id] ?: 0L,
                usualMinor = median(pastByCategory[id].orEmpty()),
            )
        }
    }

    /**
     * Comparisons worth mentioning, biggest first: clearly above usual, then clearly below.
     * A difference must be at least 25% of the usual amount (40% when below) and at least 3% of a
     * usual month, so small categories don't raise noise.
     */
    fun notable(
        comparisons: List<CategoryComparison>,
        usualMonthMinor: Long,
        maxItems: Int = 4,
    ): List<CategoryComparison> {
        val floor = (usualMonthMinor * 3L / 100L).coerceAtLeast(1L)
        val above = comparisons
            .filter { c ->
                if (c.usualMinor == 0L) {
                    c.spentMinor >= usualMonthMinor * 5L / 100L && c.spentMinor >= floor
                } else {
                    c.diffMinor >= floor && c.diffMinor * 4L >= c.usualMinor
                }
            }
            .sortedByDescending { it.diffMinor }
        val below = comparisons
            .filter { c -> c.usualMinor > 0L && -c.diffMinor >= floor && -c.diffMinor * 5L >= c.usualMinor * 2L }
            .sortedBy { it.diffMinor }
        return (above + below).take(maxItems)
    }

    /**
     * Where this month is likely to end.
     *
     * Day-to-day spend for the remaining days is the usual spend for the rest of the month, scaled by
     * how this month's pace compares with the usual pace by the same day (trusted more as the month
     * goes on). Without history it extrapolates this month's daily rate. Single purchases above a
     * quarter of a usual month still count in the total but don't change the pace.
     * Fixed costs still to come are the larger of the bills due and what fixed costs usually add
     * after this day, so a rent bill and a manually logged rent are not counted twice.
     *
     * Returns null when there is no history and fewer than 7 days of this month have passed.
     */
    fun forecast(
        expenses: List<Expense>,
        today: LocalDate,
        upcomingBills: List<UpcomingBill> = emptyList(),
        maxMonths: Int = DEFAULT_HISTORY_MONTHS,
    ): Forecast? {
        val current = YearMonth.from(today)
        val length = current.lengthOfMonth()
        val day = today.dayOfMonth
        val daysLeft = length - day
        val months = historyMonths(expenses, today, maxMonths)
        if (months.isEmpty() && day < 7) return null

        val byMonth = expenses.groupBy { YearMonth.from(it.date) }
        val thisMonth = byMonth[current].orEmpty().filter { !it.date.isAfter(today) }
        val spentSoFar = thisMonth.sumOf { it.amountMinor }
        val fixedSoFar = thisMonth.filter { it.fixed }.sumOf { it.amountMinor }
        val variableSoFar = spentSoFar - fixedSoFar

        val usualMonth = if (months.isEmpty()) null else median(months.map { m -> byMonth[m].orEmpty().sumOf { it.amountMinor } })
        val usualVariableMonth = if (months.isEmpty()) {
            null
        } else {
            median(months.map { m -> byMonth[m].orEmpty().filter { !it.fixed }.sumOf { it.amountMinor } })
        }

        val oneOffLimit = usualVariableMonth?.takeIf { it > 0L }?.let { it / 4L }
        val paceBase = thisMonth
            .filter { !it.fixed && (oneOffLimit == null || it.amountMinor <= oneOffLimit) }
            .sumOf { it.amountMinor }

        // Usual day-to-day spend per remaining day, and usual spend up to this day.
        val historyRate = if (months.isEmpty()) {
            null
        } else {
            val rates = months.mapNotNull { m ->
                val cutoff = cutoffFor(m, today)
                val remainingDays = m.lengthOfMonth() - cutoff
                if (remainingDays <= 0) return@mapNotNull null
                val after = byMonth[m].orEmpty()
                    .filter { !it.fixed && it.date.dayOfMonth > cutoff }
                    .sumOf { it.amountMinor }
                after * 1000L / remainingDays
            }
            if (rates.isEmpty()) null else median(rates) / 1000.0
        }
        val usualToDate = if (months.isEmpty()) {
            0L
        } else {
            median(
                months.map { m ->
                    val cutoff = cutoffFor(m, today)
                    byMonth[m].orEmpty().filter { !it.fixed && it.date.dayOfMonth <= cutoff }.sumOf { it.amountMinor }
                },
            )
        }

        val dayToDay = if (historyRate == null) {
            (paceBase.toDouble() / day * daysLeft).toLong()
        } else {
            // How this month compares with the usual pace so far, trusted more as the month goes on.
            val ratio = if (usualToDate > 0L) (paceBase.toDouble() / usualToDate).coerceIn(0.3, 3.0) else 1.0
            val weight = day.toDouble() / length
            (historyRate * daysLeft * (weight * ratio + (1 - weight))).toLong()
        }.coerceAtLeast(0L)

        val usualFixedAfter = if (months.isEmpty()) {
            0L
        } else {
            median(
                months.map { m ->
                    val cutoff = cutoffFor(m, today)
                    byMonth[m].orEmpty().filter { it.fixed && it.date.dayOfMonth > cutoff }.sumOf { it.amountMinor }
                },
            )
        }
        val fixedBills = upcomingBills.filter { it.fixed }.sumOf { it.amountMinor }
        val otherBills = upcomingBills.filter { !it.fixed }.sumOf { it.amountMinor }
        val fixedToCome = if (daysLeft == 0) fixedBills else maxOf(fixedBills, usualFixedAfter)
        val billsToCome = fixedToCome + otherBills

        return Forecast(
            spentSoFarMinor = spentSoFar,
            projectedMinor = spentSoFar + dayToDay + billsToCome,
            projectedVariableMinor = variableSoFar + dayToDay + otherBills,
            expectedDayToDayMinor = dayToDay,
            expectedBillsMinor = billsToCome,
            usualMonthMinor = usualMonth,
            daysLeft = daysLeft,
            historyMonths = months.size,
        )
    }
}

/** Monthly budget per category, stored in preferences as "categoryId:amountMinor,…". */
object CategoryBudgetCodec {
    fun decode(raw: String?): Map<Long, Long> =
        raw.orEmpty()
            .split(",")
            .mapNotNull { token ->
                val parts = token.trim().split(":")
                if (parts.size != 2) return@mapNotNull null
                val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                val amount = parts[1].toLongOrNull()?.takeIf { it > 0L } ?: return@mapNotNull null
                id to amount
            }
            .toMap()

    fun encode(budgets: Map<Long, Long>): String =
        budgets.filterValues { it > 0L }
            .toSortedMap()
            .entries
            .joinToString(",") { "${it.key}:${it.value}" }
}
