package com.justtrack.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class PeriodFilter(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL("All"),
    CUSTOM("Custom"),
}

data class PeriodWindow(
    val filter: PeriodFilter,
    val anchorDate: LocalDate,
    val customStartDate: LocalDate? = null,
    val customEndDate: LocalDate? = null,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
) {
    val startDate: LocalDate
        get() = when (filter) {
            PeriodFilter.DAY -> anchorDate
            PeriodFilter.WEEK -> anchorDate.with(TemporalAdjusters.previousOrSame(weekStart))
            PeriodFilter.MONTH -> anchorDate.withDayOfMonth(1)
            PeriodFilter.YEAR -> anchorDate.withDayOfYear(1)
            PeriodFilter.ALL -> LocalDate.of(1970, 1, 1)
            PeriodFilter.CUSTOM -> {
                val s = customStartDate ?: anchorDate.withDayOfMonth(1)
                val e = customEndDate ?: anchorDate
                if (s <= e) s else e
            }
        }

    val endDate: LocalDate
        get() = when (filter) {
            PeriodFilter.DAY -> anchorDate
            PeriodFilter.WEEK -> startDate.plusDays(6)
            PeriodFilter.MONTH -> YearMonth.from(anchorDate).atEndOfMonth()
            PeriodFilter.YEAR -> anchorDate.withMonth(12).withDayOfMonth(31)
            PeriodFilter.ALL -> LocalDate.of(2100, 12, 31)
            PeriodFilter.CUSTOM -> {
                val s = customStartDate ?: anchorDate.withDayOfMonth(1)
                val e = customEndDate ?: anchorDate
                if (e >= s) e else s
            }
        }

    val startEpochDay: Long get() = startDate.toEpochDay()
    val endEpochDay: Long get() = endDate.toEpochDay()

    fun canShiftForward(today: LocalDate = LocalDate.now()): Boolean = when (filter) {
        PeriodFilter.DAY -> anchorDate.isBefore(today)
        PeriodFilter.WEEK -> startDate.plusWeeks(1) <= today
        PeriodFilter.MONTH -> YearMonth.from(anchorDate) < YearMonth.from(today)
        PeriodFilter.YEAR -> anchorDate.year < today.year
        PeriodFilter.ALL, PeriodFilter.CUSTOM -> false
    }

    fun shift(delta: Long): PeriodWindow {
        val today = LocalDate.now()
        if (delta > 0L && !canShiftForward(today)) return this
        val next = when (filter) {
            PeriodFilter.DAY -> anchorDate.plusDays(delta)
            PeriodFilter.WEEK -> anchorDate.plusWeeks(delta)
            PeriodFilter.MONTH -> anchorDate.plusMonths(delta)
            PeriodFilter.YEAR -> anchorDate.plusYears(delta)
            PeriodFilter.ALL, PeriodFilter.CUSTOM -> anchorDate
        }
        val clamped = if (delta > 0L && next.isAfter(today)) today else next
        return copy(anchorDate = clamped)
    }

    fun formattedTitle(today: LocalDate = LocalDate.now()): String = when (filter) {
        PeriodFilter.DAY -> when (anchorDate) {
            today -> "Today, ${anchorDate.format(dayMonthFormatter)}"
            today.minusDays(1) -> "Yesterday, ${anchorDate.format(dayMonthFormatter)}"
            else -> anchorDate.format(fullDayFormatter)
        }
        PeriodFilter.WEEK -> {
            val s = startDate
            val e = endDate
            if (s.month == e.month) {
                "${s.dayOfMonth}–${e.dayOfMonth} ${s.format(monthYearShortFormatter)}"
            } else {
                "${s.format(dayMonthFormatter)} – ${e.format(dayMonthFormatter)}"
            }
        }
        PeriodFilter.MONTH -> anchorDate.format(monthYearFormatter)
        PeriodFilter.YEAR -> anchorDate.year.toString()
        PeriodFilter.ALL -> "All Time"
        PeriodFilter.CUSTOM -> "${startDate.format(dayMonthFormatter)} – ${endDate.format(dayMonthFormatter)}"
    }

    companion object {
        private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMM")
        private val fullDayFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
        private val monthYearShortFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
        private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    }
}
