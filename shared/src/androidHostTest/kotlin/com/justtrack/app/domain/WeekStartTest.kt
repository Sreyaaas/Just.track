package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

class WeekStartTest {
    private val wednesday = LocalDate.of(2026, 12, 9)

    @Test
    fun mondayWeekByDefault() {
        val w = PeriodWindow(PeriodFilter.WEEK, wednesday)
        assertEquals(LocalDate.of(2026, 12, 7), w.startDate)
        assertEquals(LocalDate.of(2026, 12, 13), w.endDate)
    }

    @Test
    fun sundayWeekWhenChosen() {
        val w = PeriodWindow(PeriodFilter.WEEK, wednesday, weekStart = DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 12, 6), w.startDate)
        assertEquals(LocalDate.of(2026, 12, 12), w.endDate)
        // Shifting keeps the chosen start day.
        assertEquals(LocalDate.of(2026, 11, 29), w.shift(-1).startDate)
    }

    @Test
    fun sundayItselfStartsItsWeek() {
        val sunday = LocalDate.of(2026, 12, 6)
        assertEquals(sunday, PeriodWindow(PeriodFilter.WEEK, sunday, weekStart = DayOfWeek.SUNDAY).startDate)
        assertEquals(LocalDate.of(2026, 11, 30), PeriodWindow(PeriodFilter.WEEK, sunday).startDate)
    }
}
