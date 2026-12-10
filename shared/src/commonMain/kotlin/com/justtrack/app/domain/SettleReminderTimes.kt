package com.justtrack.app.domain

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime

/** Quick choices for "remind me", relative to [now]. */
object SettleReminderTimes {

    data class Choice(val label: String, val at: LocalDateTime)

    val MORNING: LocalTime = LocalTime(10, 0)
    private val EVENING: LocalTime = LocalTime(20, 0)
    private val EVENING_LESS_AN_HOUR: LocalTime = LocalTime(19, 0)

    fun choices(now: LocalDateTime): List<Choice> = buildList {
        // "This evening" only makes sense while there's at least an hour to go.
        if (now.time < EVENING_LESS_AN_HOUR) {
            add(Choice("This evening", now.date.atTime(EVENING)))
        }
        add(Choice("Tomorrow morning", now.date.plusDays(1).atTime(MORNING)))
        add(Choice("In 3 days", now.date.plusDays(3).atTime(MORNING)))
        add(Choice("Next week", now.date.next(DayOfWeek.MONDAY).atTime(MORNING)))
    }

    private val DAY_TIMES = listOf(LocalTime(9, 0), LocalTime(13, 0), LocalTime(18, 0), LocalTime(21, 0))

    /** The usual times on [day] that are still ahead, with a few minutes to spare. */
    fun timesOn(day: LocalDate, now: LocalDateTime): List<LocalTime> = DAY_TIMES.filter { time ->
        day > now.date || (day == now.date && time.toSecondOfDay() > now.time.toSecondOfDay() + 300)
    }

    /** Where the picker starts: the next usual time today, or tomorrow morning when today is done. */
    fun suggestion(now: LocalDateTime): LocalDateTime =
        timesOn(now.date, now).firstOrNull()?.let { now.date.atTime(it) } ?: now.date.plusDays(1).atTime(DAY_TIMES.first())

    /** A picked calendar day becomes 10 AM that day. */
    fun onDay(day: LocalDate): LocalDateTime = day.atTime(MORNING)

    fun describe(at: LocalDateTime, now: LocalDateTime): String {
        val time = DateText.time12(at)
        val days = at.date.toEpochDay() - now.date.toEpochDay()
        return when (days) {
            0L -> "Today, $time"
            1L -> "Tomorrow, $time"
            in 2L..6L -> DateText.dayShort(at.date.dayOfWeek) + ", $time"
            else -> DateText.dayMonth(at.date) + ", $time"
        }
    }
}
