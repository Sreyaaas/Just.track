package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringIouTest {
    private val wifi = RecurringIou(
        id = 1, friend = "Rahul", amountMinor = 50_000, currency = "INR",
        theyOweMe = false, note = "Wi-Fi", dayOfMonth = 1, lastAddedMonth = "2026-12",
    )

    @Test
    fun nothingDueUntilNextMonthsDay() {
        assertEquals(emptyList<LocalDate>(), RecurringIous.dueDates(wifi, LocalDate.of(2026, 12, 31)))
        assertEquals(listOf(LocalDate.of(2027, 1, 1)), RecurringIous.dueDates(wifi, LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun catchesUpMissedMonths() {
        val due = RecurringIous.dueDates(wifi.copy(dayOfMonth = 15), LocalDate.of(2027, 3, 10))
        assertEquals(listOf(LocalDate.of(2027, 1, 15), LocalDate.of(2027, 2, 15)), due)
    }

    @Test
    fun shortMonthsUseTheirLastDay() {
        val due = RecurringIous.dueDates(wifi.copy(dayOfMonth = 31, lastAddedMonth = "2027-01"), LocalDate.of(2027, 2, 28))
        assertEquals(listOf(LocalDate.of(2027, 2, 28)), due)
    }

    @Test
    fun neverMoreThanAYearAtOnce() {
        val due = RecurringIous.dueDates(wifi.copy(lastAddedMonth = "2020-01"), LocalDate.of(2027, 6, 20))
        assertEquals(12, due.size)
        assertEquals(LocalDate.of(2027, 6, 1), due.last())
    }

    @Test
    fun survivesStorage() {
        val rules = listOf(wifi, wifi.copy(id = 2, friend = "Anu", theyOweMe = true))
        assertEquals(rules, RecurringIous.decode(RecurringIous.encode(rules)))
        assertEquals(emptyList<RecurringIou>(), RecurringIous.decode("not json"))
        assertEquals("1st", RecurringIous.ordinal(1))
        assertEquals("12th", RecurringIous.ordinal(12))
        assertEquals("23rd", RecurringIous.ordinal(23))
    }
}
