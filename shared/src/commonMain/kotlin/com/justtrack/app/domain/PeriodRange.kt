package com.justtrack.app.domain

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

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
    /**
     * The day of the month to return to while stepping through months or years, so going from
     * 31 Jan to February and back lands on 31 Jan again, not the 28th.
     */
    val stickyDayOfMonth: Int? = null,
) {
    /** Enough to come back to this kind of period later: "WEEK", or "CUSTOM:20700:20720". */
    fun saved(): String =
        if (filter == PeriodFilter.CUSTOM) "CUSTOM:$startEpochDay:$endEpochDay" else filter.name

    val startDate: LocalDate
        get() = when (filter) {
            PeriodFilter.DAY -> anchorDate
            PeriodFilter.WEEK -> anchorDate.previousOrSame(weekStart)
            PeriodFilter.MONTH -> anchorDate.withDayOfMonth(1)
            PeriodFilter.YEAR -> LocalDate(anchorDate.year, 1, 1)
            PeriodFilter.ALL -> LocalDate(1970, 1, 1)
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
            PeriodFilter.MONTH -> yearMonthOf(anchorDate).atEndOfMonth()
            PeriodFilter.YEAR -> LocalDate(anchorDate.year, 12, 31)
            PeriodFilter.ALL -> LocalDate(2100, 12, 31)
            PeriodFilter.CUSTOM -> {
                val s = customStartDate ?: anchorDate.withDayOfMonth(1)
                val e = customEndDate ?: anchorDate
                if (e >= s) e else s
            }
        }

    val startEpochDay: Long get() = startDate.toEpochDay()
    val endEpochDay: Long get() = endDate.toEpochDay()

    companion object {
        /** The period [saved] describes, around [today]; this month when it can't be read. */
        fun opening(saved: String, today: LocalDate, weekStart: DayOfWeek): PeriodWindow {
            val parts = saved.split(":")
            val filter = PeriodFilter.entries.firstOrNull { it.name == parts[0] } ?: PeriodFilter.MONTH
            if (filter != PeriodFilter.CUSTOM) return PeriodWindow(filter, today, weekStart = weekStart)
            val from = parts.getOrNull(1)?.toLongOrNull()
            val to = parts.getOrNull(2)?.toLongOrNull()
            if (from == null || to == null) return PeriodWindow(PeriodFilter.MONTH, today, weekStart = weekStart)
            return PeriodWindow(filter, dateOfEpochDay(to), dateOfEpochDay(from), dateOfEpochDay(to), weekStart)
        }
    }

    fun canShiftForward(today: LocalDate = todayLocal()): Boolean = when (filter) {
        PeriodFilter.DAY -> anchorDate.isBefore(today)
        PeriodFilter.WEEK -> startDate.plusWeeks(1) <= today
        PeriodFilter.MONTH -> yearMonthOf(anchorDate) < yearMonthOf(today)
        PeriodFilter.YEAR -> anchorDate.year < today.year
        PeriodFilter.ALL, PeriodFilter.CUSTOM -> false
    }

    fun shift(delta: Long): PeriodWindow = shift(delta, todayLocal())

    fun shift(delta: Long, today: LocalDate): PeriodWindow {
        if (delta > 0L && !canShiftForward(today)) return this
        val day = stickyDayOfMonth ?: anchorDate.day
        val next = when (filter) {
            PeriodFilter.DAY -> anchorDate.plusDays(delta)
            PeriodFilter.WEEK -> anchorDate.plusWeeks(delta)
            PeriodFilter.MONTH -> yearMonthOf(anchorDate).plusMonths(delta).let { it.atDay(minOf(day, it.lengthOfMonth())) }
            PeriodFilter.YEAR -> yearMonthOf(anchorDate).plusYears(delta).let { it.atDay(minOf(day, it.lengthOfMonth())) }
            PeriodFilter.ALL, PeriodFilter.CUSTOM -> anchorDate
        }
        val clamped = if (delta > 0L && next.isAfter(today)) today else next
        val sticky = if (filter == PeriodFilter.MONTH || filter == PeriodFilter.YEAR) day else null
        return copy(anchorDate = clamped, stickyDayOfMonth = sticky)
    }

    fun formattedTitle(today: LocalDate = todayLocal()): String = when (filter) {
        PeriodFilter.DAY -> when (anchorDate) {
            today -> "Today, ${DateText.dayMonth(anchorDate)}"
            today.minusDays(1) -> "Yesterday, ${DateText.dayMonth(anchorDate)}"
            else -> DateText.fullDay(anchorDate)
        }
        PeriodFilter.WEEK -> {
            val s = startDate
            val e = endDate
            if (s.month == e.month) {
                "${s.day}–${e.day} ${DateText.monthYearShort(yearMonthOf(s))}"
            } else {
                "${DateText.dayMonth(s)} – ${DateText.dayMonth(e)}"
            }
        }
        PeriodFilter.MONTH -> DateText.monthYear(yearMonthOf(anchorDate))
        PeriodFilter.YEAR -> anchorDate.year.toString()
        PeriodFilter.ALL -> "All Time"
        PeriodFilter.CUSTOM -> "${DateText.dayMonth(startDate)} – ${DateText.dayMonth(endDate)}"
    }
}
