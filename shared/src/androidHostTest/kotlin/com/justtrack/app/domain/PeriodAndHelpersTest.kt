package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodAndHelpersTest {

    @Test
    fun opensOnThePeriodLastPicked() {
        val today = LocalDate(2026, 12, 10)
        val monday = kotlinx.datetime.DayOfWeek.MONDAY
        fun opening(saved: String) = PeriodWindow.opening(saved, today, monday)

        PeriodFilter.entries.filter { it != PeriodFilter.CUSTOM }.forEach {
            assertEquals(PeriodWindow(it, today), opening(PeriodWindow(it, today.minusDays(400)).saved()))
        }
        val custom = PeriodWindow(PeriodFilter.CUSTOM, today, LocalDate(2026, 10, 3), LocalDate(2026, 11, 20))
        assertEquals(custom.startDate to custom.endDate, opening(custom.saved()).let { it.startDate to it.endDate })
        listOf("", "CUSTOM", "CUSTOM:x:y", "FORTNIGHT").forEach { assertEquals(PeriodFilter.MONTH, opening(it).filter) }
    }

    @Test
    fun canShiftForwardBlocksFuturePeriods() {
        val today = LocalDate.now()
        assertFalse(PeriodWindow(PeriodFilter.DAY, today).canShiftForward(today))
        assertTrue(PeriodWindow(PeriodFilter.DAY, today.minusDays(1)).canShiftForward(today))

        assertFalse(PeriodWindow(PeriodFilter.WEEK, today).canShiftForward(today))
        assertTrue(PeriodWindow(PeriodFilter.WEEK, today.minusWeeks(1)).canShiftForward(today))

        assertFalse(PeriodWindow(PeriodFilter.MONTH, today).canShiftForward(today))
        assertTrue(PeriodWindow(PeriodFilter.MONTH, today.minusMonths(1)).canShiftForward(today))

        assertFalse(PeriodWindow(PeriodFilter.YEAR, today).canShiftForward(today))
        assertTrue(PeriodWindow(PeriodFilter.YEAR, today.minusYears(1)).canShiftForward(today))

        assertFalse(PeriodWindow(PeriodFilter.ALL, today).canShiftForward(today))
        assertFalse(PeriodWindow(PeriodFilter.CUSTOM, today).canShiftForward(today))
    }

    @Test
    fun shiftDoesNotAdvancePastTodayButAllowsPast() {
        val today = LocalDate.now()
        val currentMonth = PeriodWindow(PeriodFilter.MONTH, today)
        assertEquals(currentMonth, currentMonth.shift(1L))

        val prevMonth = currentMonth.shift(-1L)
        assertEquals(today.minusMonths(1), prevMonth.anchorDate)
        assertTrue(prevMonth.canShiftForward(today))
        assertFalse(prevMonth.shift(1L).anchorDate.isAfter(today))
    }

    @Test
    fun lifeHoursHelperRespectsIncomeAndMonthlyWorkHours() {
        assertNull(LifeHoursHelper.formatWorkHours(amountMinor = 50000L, monthlyIncomeMinor = 0L))
        assertNull(LifeHoursHelper.formatWorkHours(amountMinor = 100L, monthlyIncomeMinor = 1600000L, monthlyWorkHours = 160))

        // 160,000 minor / 160h = 1,000 minor/hr -> 5,000 minor = 5.0 hrs
        assertEquals("5.0 hrs of work", LifeHoursHelper.formatWorkHours(5000L, 160000L, 160))
        // Custom 100h -> 1,600 minor/hr -> 8,000 minor = 5.0 hrs
        assertEquals("5.0 hrs of work", LifeHoursHelper.formatWorkHours(8000L, 160000L, 100))
        // >= 40 hrs includes days
        assertEquals("48 hrs (6.0d) of work", LifeHoursHelper.formatWorkHours(48000L, 160000L, 160))
    }

    @Test
    fun wishlistShareParserExtractsTitleStoreUrlAndPrice() {
        val parsed = WishlistShareParser.parse(
            "Sony WH-1000XM5 Headphones ₹24,990 https://www.amazon.in/dp/B09XS7JWHH",
        )
        assertTrue(parsed.title.contains("Sony WH-1000XM5"))
        assertEquals("Amazon", parsed.storeName)
        assertEquals("https://www.amazon.in/dp/B09XS7JWHH", parsed.url)
        assertEquals(2499000L, parsed.priceMinor)
    }
}
