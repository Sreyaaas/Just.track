package com.justtrack.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Quick choices for "remind me to settle up", relative to [now]. */
object SettleReminderTimes {

    data class Choice(val label: String, val at: LocalDateTime)

    val MORNING: LocalTime = LocalTime.of(10, 0)
    private val EVENING: LocalTime = LocalTime.of(20, 0)

    fun choices(now: LocalDateTime): List<Choice> = buildList {
        // "This evening" only makes sense while there's at least an hour to go.
        if (now.toLocalTime().isBefore(EVENING.minusHours(1))) {
            add(Choice("This evening", now.toLocalDate().atTime(EVENING)))
        }
        add(Choice("Tomorrow morning", now.toLocalDate().plusDays(1).atTime(MORNING)))
        add(Choice("In 3 days", now.toLocalDate().plusDays(3).atTime(MORNING)))
        add(Choice("Next week", now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(MORNING)))
    }

    /** A picked calendar day becomes 10 AM that day. */
    fun onDay(day: LocalDate): LocalDateTime = day.atTime(MORNING)

    fun describe(at: LocalDateTime, now: LocalDateTime): String {
        val time = at.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
        val days = at.toLocalDate().toEpochDay() - now.toLocalDate().toEpochDay()
        return when (days) {
            0L -> "Today, $time"
            1L -> "Tomorrow, $time"
            in 2L..6L -> at.format(DateTimeFormatter.ofPattern("EEE", Locale.US)) + ", $time"
            else -> at.format(DateTimeFormatter.ofPattern("d MMM", Locale.US)) + ", $time"
        }
    }
}
