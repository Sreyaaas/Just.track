package com.justtrack.app.domain

import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

/** Numbers behind the spend analysis screen. Only expenses count; days after today are left out. */
object SpendAnalysis {
    const val SMALL_SPEND_FLOOR_MINOR = 100_00L
    const val MEANINGFUL_BASE_MINOR = 500_00L

    /**
     * A date range. [months] is set when the range is whole calendar months, so the previous
     * period is the same months shifted back rather than the same number of days.
     */
    data class Period(val start: LocalDate, val end: LocalDate, val months: Int? = null) {
        val days: Long get() = (end.toEpochDay() - start.toEpochDay()) + 1

        fun previous(): Period = if (months != null) {
            Period(start.minusMonths(months.toLong()), start.minusDays(1), months)
        } else {
            Period(start.minusDays(days), start.minusDays(1), null)
        }

        fun isRunning(today: LocalDate): Boolean = !today.isBefore(start) && today.isBefore(end)

        /** Last day counted: the end, or today while the period is still running. */
        fun countedEnd(today: LocalDate): LocalDate = when {
            today.isBefore(start) -> start.minusDays(1)
            today.isBefore(end) -> today
            else -> end
        }

        fun countedDays(today: LocalDate): Long = (countedEnd(today).toEpochDay() - start.toEpochDay()) + 1

        /** The stretch of the previous period that lines up with what has been counted so far. */
        fun comparable(today: LocalDate): Period {
            val prev = previous()
            if (!isRunning(today)) return prev
            val cutoff = if (months != null) {
                minOf(today.minusMonths(months.toLong()), prev.end)
            } else {
                prev.start.plusDays(countedDays(today) - 1)
            }
            return Period(prev.start, cutoff, months)
        }

        companion object {
            fun month(month: YearMonth) = Period(month.atDay(1), month.atEndOfMonth(), 1)

            fun lastMonths(count: Int, today: LocalDate): Period {
                val current = yearMonthOf(today)
                return Period(current.minusMonths(count - 1L).atDay(1), current.atEndOfMonth(), count)
            }

            fun year(year: Int) = Period(LocalDate(year, 1, 1), LocalDate(year, 12, 31), 12)
        }
    }

    fun expenses(all: List<TransactionDetailRow>): List<TransactionDetailRow> =
        all.filter { it.type == TransactionType.EXPENSE && it.mySpendMinor > 0L }

    fun between(expenses: List<TransactionDetailRow>, start: LocalDate, end: LocalDate): List<TransactionDetailRow> {
        val s = start.toEpochDay()
        val e = end.toEpochDay()
        return expenses.filter { it.dateEpochDay in s..e }
    }

    /** Expenses inside [period], up to today. */
    fun counted(expenses: List<TransactionDetailRow>, period: Period, today: LocalDate) =
        between(expenses, period.start, period.countedEnd(today))

    data class Headline(
        val totalMinor: Long,
        val previousMinor: Long,
        /** Everything spent, spread over the days counted. */
        val dailyAvgMinor: Long,
        /** The same, leaving out rent, bills and one-off spikes. */
        val everydayDailyAvgMinor: Long,
        val savedPercent: Int?,
        val comparedSoFar: Boolean,
    ) {
        val changeMinor: Long get() = totalMinor - previousMinor
        val hasPrevious: Boolean get() = previousMinor > 0L
    }

    fun headline(
        expenses: List<TransactionDetailRow>,
        period: Period,
        today: LocalDate,
        monthlyIncomeMinor: Long,
    ): Headline {
        val current = counted(expenses, period, today)
        val total = current.sumOf { it.mySpendMinor }
        val comparable = period.comparable(today)
        val previous = between(expenses, comparable.start, comparable.end).sumOf { it.mySpendMinor }
        val days = period.countedDays(today).coerceAtLeast(1L)
        val avg = SpendAnalysisHelper.computeDailyAverage(current, days, excludeOutliers = true)
        val income = incomeFor(period.start, period.countedEnd(today), monthlyIncomeMinor)
        val saved = if (income > 0.0) (((income - total) / income) * 100.0).roundToInt() else null
        return Headline(
            totalMinor = total,
            previousMinor = previous,
            dailyAvgMinor = avg.rawDailyAvgMinor,
            everydayDailyAvgMinor = avg.coreDailyAvgMinor,
            savedPercent = saved,
            comparedSoFar = period.isRunning(today),
        )
    }

    /** Monthly income spread over the days covered, month by month. */
    fun incomeFor(start: LocalDate, end: LocalDate, monthlyIncomeMinor: Long): Double {
        if (monthlyIncomeMinor <= 0L || end.isBefore(start)) return 0.0
        var total = 0.0
        var month = yearMonthOf(start)
        val last = yearMonthOf(end)
        while (!month.isAfter(last)) {
            val from = maxOf(start, month.atDay(1))
            val to = minOf(end, month.atEndOfMonth())
            val covered = (to.toEpochDay() - from.toEpochDay()) + 1
            total += monthlyIncomeMinor.toDouble() * covered / month.lengthOfMonth()
            month = month.plusMonths(1)
        }
        return total
    }

    /** Running totals by day of month, index 0 being the 1st. */
    data class MonthPace(
        val month: YearMonth,
        val current: List<Long>,
        val previous: List<Long>,
        val average: List<Long>?,
        val todayIndex: Int?,
    )

    fun monthPace(expenses: List<TransactionDetailRow>, month: YearMonth, today: LocalDate): MonthPace {
        val thisMonth = yearMonthOf(today)
        val shownDays = when {
            month.isAfter(thisMonth) -> 0
            month == thisMonth -> today.day
            else -> month.lengthOfMonth()
        }
        val current = runningTotals(expenses, month, month.lengthOfMonth()).take(shownDays)
        val previous = runningTotals(expenses, month.minusMonths(1), month.minusMonths(1).lengthOfMonth())

        val earlier = (1..3).map { month.minusMonths(it.toLong()) }
            .filter { m -> between(expenses, m.atDay(1), m.atEndOfMonth()).isNotEmpty() }
        val average = if (earlier.isEmpty()) null else {
            val curves = earlier.map { runningTotals(expenses, it, month.lengthOfMonth()) }
            (0 until month.lengthOfMonth()).map { day -> curves.sumOf { it[day] } / curves.size }
        }
        return MonthPace(
            month = month,
            current = current,
            previous = previous,
            average = average,
            todayIndex = if (month == thisMonth) today.day - 1 else null,
        )
    }

    /** Cumulative spend for each of [length] days; days past the month's end keep its total. */
    private fun runningTotals(expenses: List<TransactionDetailRow>, month: YearMonth, length: Int): List<Long> {
        val byDay = LongArray(length)
        between(expenses, month.atDay(1), month.atEndOfMonth()).forEach {
            val day = dateOfEpochDay(it.dateEpochDay).day - 1
            if (day < length) byDay[day] += it.mySpendMinor
        }
        var sum = 0L
        return byDay.map { sum += it; sum }
    }

    data class MonthTotal(val month: YearMonth, val totalMinor: Long)

    fun monthlyTotals(expenses: List<TransactionDetailRow>, period: Period, today: LocalDate): List<MonthTotal> {
        val end = period.countedEnd(today)
        if (end.isBefore(period.start)) return emptyList()
        val first = yearMonthOf(period.start)
        val last = yearMonthOf(end)
        val months = generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.toList()
        val current = between(expenses, period.start, end)
        return months.map { m ->
            val s = m.atDay(1).toEpochDay()
            val e = m.atEndOfMonth().toEpochDay()
            MonthTotal(m, current.filter { it.dateEpochDay in s..e }.sumOf { it.mySpendMinor })
        }
    }

    /** Average of the bars, leaving out a month that is still running unless it is the only one. */
    fun monthlyAverage(totals: List<MonthTotal>, today: LocalDate): Long {
        val running = yearMonthOf(today)
        val complete = totals.filter { it.month != running }.ifEmpty { totals }
        return if (complete.isEmpty()) 0L else complete.sumOf { it.totalMinor } / complete.size
    }

    data class CategoryChange(
        val categoryId: Long?,
        val name: String,
        val currentMinor: Long,
        val previousMinor: Long,
    ) {
        val changeMinor: Long get() = currentMinor - previousMinor
        /**
         * Change as a percent, only when it means something: null when the category is new, gone,
         * started from under ₹500, or moved more than threefold.
         */
        val percent: Int? get() {
            if (previousMinor < MEANINGFUL_BASE_MINOR || currentMinor == 0L) return null
            val pct = ((changeMinor * 100.0) / previousMinor).roundToInt()
            return pct.takeIf { abs(it) <= 300 }
        }
    }

    data class Changes(val rose: List<CategoryChange>, val fell: List<CategoryChange>)

    fun categoryChanges(
        expenses: List<TransactionDetailRow>,
        period: Period,
        today: LocalDate,
        limit: Int = 3,
    ): Changes {
        val comparable = period.comparable(today)
        val now = byCategory(counted(expenses, period, today))
        val before = byCategory(between(expenses, comparable.start, comparable.end))
        val all = (now.keys + before.keys).map { id ->
            CategoryChange(
                categoryId = id,
                name = now[id]?.first ?: before[id]?.first ?: UNCATEGORIZED,
                currentMinor = now[id]?.second ?: 0L,
                previousMinor = before[id]?.second ?: 0L,
            )
        }
        return Changes(
            rose = all.filter { it.changeMinor > 0L }.sortedByDescending { it.changeMinor }.take(limit),
            fell = all.filter { it.changeMinor < 0L }.sortedBy { it.changeMinor }.take(limit),
        )
    }

    private fun byCategory(list: List<TransactionDetailRow>): Map<Long?, Pair<String, Long>> =
        list.groupBy { it.categoryId }.mapValues { (_, rows) ->
            (rows.first().categoryName ?: UNCATEGORIZED) to rows.sumOf { it.mySpendMinor }
        }

    const val UNCATEGORIZED = "Uncategorized"

    data class CategoryShare(
        val categoryId: Long?,
        val name: String,
        val iconKey: String?,
        val colorHex: Long?,
        val totalMinor: Long,
        val count: Int,
        val share: Float,
        /** Six monthly totals, oldest first, ending with the period's last counted month. */
        val trend: List<Long>,
    )

    fun categoryShares(expenses: List<TransactionDetailRow>, period: Period, today: LocalDate): List<CategoryShare> {
        val current = counted(expenses, period, today)
        val total = current.sumOf { it.mySpendMinor }
        if (total <= 0L) return emptyList()
        val lastMonth = yearMonthOf(maxOf(period.countedEnd(today), period.start))
        val months = (5 downTo 0).map { lastMonth.minusMonths(it.toLong()) }
        return current.groupBy { it.categoryId }.map { (id, rows) ->
            val amount = rows.sumOf { it.mySpendMinor }
            val inCategory = expenses.filter { it.categoryId == id }
            CategoryShare(
                categoryId = id,
                name = rows.first().categoryName ?: UNCATEGORIZED,
                iconKey = rows.first().categoryIconKey,
                colorHex = rows.first().categoryColorHex,
                totalMinor = amount,
                count = rows.size,
                share = amount.toFloat() / total.toFloat(),
                trend = months.map { m -> between(inCategory, m.atDay(1), m.atEndOfMonth()).sumOf { it.mySpendMinor } },
            )
        }.sortedByDescending { it.totalMinor }
    }

    /** A bill payment: same category as a recurring bill, with the bill's name in the note. */
    fun isFixed(tx: TransactionDetailRow, bills: List<RecurringBillEntity>): Boolean {
        val note = tx.description.trim().lowercase()
        if (note.isEmpty()) return false
        return bills.any { bill ->
            val name = bill.name.trim().lowercase()
            name.isNotEmpty() && bill.categoryId == tx.categoryId && note.contains(name)
        }
    }

    data class FixedSplit(val fixedMinor: Long, val everydayMinor: Long) {
        val totalMinor: Long get() = fixedMinor + everydayMinor
    }

    fun fixedSplit(current: List<TransactionDetailRow>, bills: List<RecurringBillEntity>): FixedSplit {
        val (fixed, everyday) = current.partition { isFixed(it, bills) }
        return FixedSplit(fixed.sumOf { it.mySpendMinor }, everyday.sumOf { it.mySpendMinor })
    }

    data class RepeatedNote(val note: String, val count: Int, val totalMinor: Long)

    data class SmallSpends(
        val thresholdMinor: Long,
        val count: Int,
        val totalMinor: Long,
        val repeated: List<RepeatedNote>,
    )

    /** Expenses at or under the 30th percentile, with the threshold never below ₹100. */
    fun smallSpends(current: List<TransactionDetailRow>, noteLimit: Int = 5): SmallSpends {
        val amounts = current.map { it.mySpendMinor }.sorted()
        val percentile = if (amounts.isEmpty()) 0L else amounts[((amounts.size - 1) * 0.3).toInt()]
        val threshold = maxOf(percentile, SMALL_SPEND_FLOOR_MINOR)
        val small = current.filter { it.mySpendMinor <= threshold }
        val repeated = current.filter { it.description.isNotBlank() }
            .groupBy { it.description.trim().lowercase() }
            .filter { it.value.size >= 2 }
            .map { (_, rows) -> RepeatedNote(rows.first().description.trim(), rows.size, rows.sumOf { it.mySpendMinor }) }
            .sortedWith(compareByDescending<RepeatedNote> { it.count }.thenByDescending { it.totalMinor })
            .take(noteLimit)
        return SmallSpends(threshold, small.size, small.sumOf { it.mySpendMinor }, repeated)
    }

    /** [level] runs from 0 (nothing spent) to 4 (the heaviest quarter of spending days). */
    data class DayCell(val date: LocalDate, val totalMinor: Long, val level: Int)

    fun calendar(current: List<TransactionDetailRow>, month: YearMonth): List<DayCell> {
        val totals = (1..month.lengthOfMonth()).map { d ->
            val day = month.atDay(d)
            day to current.filter { it.dateEpochDay == day.toEpochDay() }.sumOf { it.mySpendMinor }
        }
        val spendDays = totals.map { it.second }.filter { it > 0L }.sorted()
        return totals.map { (day, total) ->
            val level = if (total <= 0L) 0 else {
                val below = spendDays.count { it < total }
                1 + (below * 4 / spendDays.size).coerceAtMost(3)
            }
            DayCell(day, total, level)
        }
    }

    data class WeekdayAverage(val day: DayOfWeek, val averageMinor: Long)

    /** Spend per weekday divided by how many of that weekday the range has counted, spend or not. */
    fun weekdayAverages(
        current: List<TransactionDetailRow>,
        period: Period,
        today: LocalDate,
        weekStart: DayOfWeek = DayOfWeek.MONDAY,
    ): List<WeekdayAverage> {
        val end = period.countedEnd(today)
        val occurrences = mutableMapOf<DayOfWeek, Int>()
        var d = period.start
        while (!d.isAfter(end)) {
            occurrences[d.dayOfWeek] = (occurrences[d.dayOfWeek] ?: 0) + 1
            d = d.plusDays(1)
        }
        val totals = current.groupBy { dateOfEpochDay(it.dateEpochDay).dayOfWeek }
            .mapValues { (_, rows) -> rows.sumOf { it.mySpendMinor } }
        return (0 until 7).map { i ->
            val day = weekStart.plusDays(i.toLong())
            val n = occurrences[day] ?: 0
            WeekdayAverage(day, if (n == 0) 0L else (totals[day] ?: 0L) / n)
        }
    }

    /** A category that costs more per day on weekends than on weekdays. */
    data class WeekendJump(val category: String, val weekendPerDayMinor: Long, val weekdayPerDayMinor: Long)

    data class WeekendVsWeekday(
        val weekendDays: Int,
        val weekdayDays: Int,
        val weekendMinor: Long,
        val weekdayMinor: Long,
        val jumps: List<WeekendJump>,
    ) {
        val weekendPerDayMinor: Long get() = if (weekendDays == 0) 0L else weekendMinor / weekendDays
        val weekdayPerDayMinor: Long get() = if (weekdayDays == 0) 0L else weekdayMinor / weekdayDays
        /** How many weekdays one weekend day costs: 2.0 means twice. Null when there's nothing to compare. */
        val ratio: Double? get() = if (weekdayPerDayMinor <= 0L || weekendPerDayMinor <= 0L) null else weekendPerDayMinor.toDouble() / weekdayPerDayMinor
    }

    /** Per day, so a month with five weekends isn't unfair to weekdays. Saturday and Sunday are the weekend. */
    fun weekendVsWeekday(current: List<TransactionDetailRow>, period: Period, today: LocalDate): WeekendVsWeekday {
        fun weekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
        val end = period.countedEnd(today)
        var we = 0; var wd = 0
        var d = period.start
        while (!d.isAfter(end)) { if (weekend(d)) we++ else wd++; d = d.plusDays(1) }
        val (weRows, wdRows) = current.partition { weekend(dateOfEpochDay(it.dateEpochDay)) }
        val weBy = weRows.groupBy { it.categoryName ?: "Other" }.mapValues { (_, r) -> r.sumOf { it.mySpendMinor } }
        val wdBy = wdRows.groupBy { it.categoryName ?: "Other" }.mapValues { (_, r) -> r.sumOf { it.mySpendMinor } }
        val jumps = if (we == 0 || wd == 0) emptyList() else weBy.map { (cat, total) -> WeekendJump(cat, total / we, (wdBy[cat] ?: 0L) / wd) }
            .filter { it.weekendPerDayMinor > it.weekdayPerDayMinor }
            .sortedByDescending { it.weekendPerDayMinor - it.weekdayPerDayMinor }
            .take(3)
        return WeekendVsWeekday(we, wd, weRows.sumOf { it.mySpendMinor }, wdRows.sumOf { it.mySpendMinor }, jumps)
    }

    fun biggest(current: List<TransactionDetailRow>, limit: Int = 5): List<TransactionDetailRow> =
        current.sortedByDescending { it.mySpendMinor }.take(limit)

    fun percentOf(part: Long, whole: Long): Int =
        if (whole == 0L) 0 else ((abs(part).toDouble() * 100.0) / abs(whole)).roundToInt()
}
