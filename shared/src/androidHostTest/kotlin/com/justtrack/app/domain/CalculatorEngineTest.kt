package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorEngineTest {

    @Test
    fun evaluatesInlineArithmeticRespectingPrecedence() {
        assertEquals(15000L, CalculatorEngine.evaluateMinor("120+30"))
        assertEquals(26000L, CalculatorEngine.evaluateMinor("150*2-40"))
        assertEquals(12550L, CalculatorEngine.evaluateMinor("251/2"))
        assertEquals(9000L, CalculatorEngine.evaluateMinor("90+"))
    }

    @Test
    fun rejectsZeroOrInvalidExpressions() {
        assertNull(CalculatorEngine.evaluateMinor(""))
        assertNull(CalculatorEngine.evaluateMinor("0"))
        assertNull(CalculatorEngine.evaluateMinor("50-80"))
        assertNull(CalculatorEngine.evaluateMinor("100/0"))
    }

    @Test
    fun formatsIndianCurrencyGrouping() {
        assertEquals("₹1,250", MoneyFormat.format(125000L, "INR"))
        assertEquals("₹1,25,000", MoneyFormat.format(12500000L, "INR"))
        assertEquals("-₹90.50", MoneyFormat.format(-9050L, "INR"))
    }

    @Test
    fun periodWindowMonthAndWeekBoundaries() {
        val anchor = LocalDate.of(2026, 12, 6) // Sunday
        val monthWindow = PeriodWindow(PeriodFilter.MONTH, anchor)
        assertEquals(LocalDate.of(2026, 12, 1), monthWindow.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), monthWindow.endDate)

        val weekWindow = PeriodWindow(PeriodFilter.WEEK, anchor)
        assertEquals(LocalDate.of(2026, 11, 30), weekWindow.startDate)
        assertEquals(LocalDate.of(2026, 12, 6), weekWindow.endDate)
    }
}
