package com.justtrack.app.domain

import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.onDay
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlinx.datetime.yearMonth

/*
 * Small java.time-style helpers over kotlinx-datetime, so the shared logic reads the same as it
 * did on Android and runs on the iPhone too.
 */

@OptIn(ExperimentalTime::class)
fun todayLocal(zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate = Clock.System.todayIn(zone)

fun dateOfEpochDay(epochDay: Long): LocalDate = LocalDate.fromEpochDays(epochDay)

fun LocalDate.toEpochDay(): Long = toEpochDays()

fun LocalDate.plusDays(days: Long): LocalDate = plus(days, DateTimeUnit.DAY)

fun LocalDate.minusDays(days: Long): LocalDate = minus(days, DateTimeUnit.DAY)

fun LocalDate.plusWeeks(weeks: Long): LocalDate = plus(weeks * 7, DateTimeUnit.DAY)

/** Same rule as java.time: the day is clamped to the target month's length. */
fun LocalDate.plusMonths(months: Long): LocalDate = plus(months, DateTimeUnit.MONTH)

fun LocalDate.minusMonths(months: Long): LocalDate = minus(months, DateTimeUnit.MONTH)

fun LocalDate.withDayOfMonth(day: Int): LocalDate = LocalDate(year, month, day)

fun LocalDate.isBefore(other: LocalDate): Boolean = this < other

fun LocalDate.isAfter(other: LocalDate): Boolean = this > other

val LocalDate.monthValue: Int get() = month.number

/** The last [weekStart] on or before this date. */
fun LocalDate.previousOrSame(weekStart: DayOfWeek): LocalDate {
    val back = (dayOfWeek.isoDayNumber - weekStart.isoDayNumber + 7) % 7
    return minusDays(back.toLong())
}

/** The first [day] strictly after this date. */
fun LocalDate.next(day: DayOfWeek): LocalDate {
    val ahead = (day.isoDayNumber - dayOfWeek.isoDayNumber + 7) % 7
    return plusDays(if (ahead == 0) 7L else ahead.toLong())
}

fun DayOfWeek.plusDays(days: Long): DayOfWeek {
    val index = ((isoDayNumber - 1 + days) % 7 + 7) % 7
    return DayOfWeek(index.toInt() + 1)
}

fun yearMonthOf(date: LocalDate): YearMonth = date.yearMonth

fun YearMonth.plusMonths(months: Long): YearMonth = plus(months, DateTimeUnit.MONTH)

fun YearMonth.minusMonths(months: Long): YearMonth = minus(months, DateTimeUnit.MONTH)

fun YearMonth.plusYears(years: Long): YearMonth = plus(years, DateTimeUnit.YEAR)

fun YearMonth.atDay(day: Int): LocalDate = onDay(day)

fun YearMonth.atEndOfMonth(): LocalDate = lastDay

fun YearMonth.lengthOfMonth(): Int = numberOfDays

fun YearMonth.isBefore(other: YearMonth): Boolean = this < other

fun YearMonth.isAfter(other: YearMonth): Boolean = this > other

/** "2026-12", the same text java.time.YearMonth.toString() gives. */
fun YearMonth.isoText(): String = "${year.toString().padStart(4, '0')}-${month.number.toString().padStart(2, '0')}"

fun parseYearMonth(text: String): YearMonth? {
    val m = Regex("""^(\d{4})-(\d{2})$""").matchEntire(text.trim()) ?: return null
    val month = m.groupValues[2].toInt()
    if (month !in 1..12) return null
    return YearMonth(m.groupValues[1].toInt(), month)
}

/** Calendar day of [millis] in [zone]. */
@OptIn(ExperimentalTime::class)
fun localDateOfMillis(millis: Long, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
    kotlin.time.Instant.fromEpochMilliseconds(millis).toLocalDateTime(zone).date

fun LocalDate.minusWeeks(weeks: Long): LocalDate = minusDays(weeks * 7)

fun LocalDate.plusYears(years: Long): LocalDate = plus(years, DateTimeUnit.YEAR)

fun LocalDate.minusYears(years: Long): LocalDate = minus(years, DateTimeUnit.YEAR)
