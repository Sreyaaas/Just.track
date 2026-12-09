package com.justtrack.app.domain

import kotlinx.datetime.LocalDate

/**
 * Saving up for a trip: how much is left to put aside and at what pace to reach [goalMinor] by
 * [byDate] (usually the trip's start date). It only tracks; it doesn't move any money.
 */
data class TripSavingsPlan(
    val goalMinor: Long,
    val savedMinor: Long,
    val byDate: LocalDate?,
    val today: LocalDate,
) {
    val remainingMinor: Long get() = (goalMinor - savedMinor).coerceAtLeast(0L)

    val progress: Float get() = if (goalMinor <= 0L) 0f else (savedMinor.toFloat() / goalMinor).coerceIn(0f, 1f)

    val reached: Boolean get() = goalMinor > 0L && savedMinor >= goalMinor

    /** Days left to save, counting today and stopping the day before [byDate]. */
    val daysLeft: Int?
        get() = byDate?.let { (it.toEpochDay() - today.toEpochDay()).toInt().coerceAtLeast(0) }

    /** Rounded up, so saving this much every day always reaches the goal. */
    val perDayMinor: Long?
        get() {
            val days = daysLeft ?: return null
            if (reached || days == 0) return null
            return ceilDiv(remainingMinor, days.toLong())
        }

    /** Per week, for longer horizons where a daily number feels too small to act on. */
    val perWeekMinor: Long?
        get() {
            val days = daysLeft ?: return null
            if (reached || days == 0) return null
            return if (days <= 7) remainingMinor else ceilDiv(remainingMinor * 7, days.toLong())
        }

    /** The date has come and the goal wasn't reached. */
    val outOfTime: Boolean get() = !reached && daysLeft == 0

    private fun ceilDiv(a: Long, b: Long): Long = if (b <= 0L) a else (a + b - 1) / b

    companion object {
        /** A deadline of its own wins; otherwise the trip's start date. */
        fun deadline(savingsBy: LocalDate?, tripStart: LocalDate?): LocalDate? = savingsBy ?: tripStart
    }
}
