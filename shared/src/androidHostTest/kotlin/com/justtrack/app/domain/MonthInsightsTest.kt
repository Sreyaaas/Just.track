package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class MonthInsightsTest {

    private val food = 1L
    private val shopping = 2L
    private val rent = 3L

    /** Six past months: food ₹100/day, rent ₹10,000 on the 5th, shopping ₹3,000 on the 20th. */
    private fun history(today: LocalDate): List<MonthInsights.Expense> {
        val current = YearMonth.from(today)
        return (1..6).flatMap { back ->
            val m = current.minusMonths(back.toLong())
            (1..m.lengthOfMonth()).map { d -> MonthInsights.Expense(food, 100_00, m.atDay(d)) } +
                MonthInsights.Expense(rent, 10_000_00, m.atDay(5), fixed = true) +
                MonthInsights.Expense(shopping, 3_000_00, m.atDay(20))
        }
    }

    @Test
    fun historySkipsMonthsBeforeTrackingStarted() {
        val today = LocalDate.of(2026, 12, 10)
        val expenses = listOf(
            MonthInsights.Expense(food, 100, LocalDate.of(2026, 9, 15)),
            MonthInsights.Expense(food, 100, LocalDate.of(2026, 11, 2)),
        )
        // September started mid-month, so only October and November count.
        assertEquals(listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10)), MonthInsights.historyMonths(expenses, today))
    }

    @Test
    fun foodAboveUsualIsNotable() {
        val today = LocalDate.of(2026, 12, 10)
        val thisMonth = (1..10).map { d -> MonthInsights.Expense(food, 250_00, today.withDayOfMonth(d)) }
        val all = history(today) + thisMonth
        val comparisons = MonthInsights.compareWithUsual(all, today)
        val foodRow = comparisons.first { it.categoryId == food }
        assertEquals(1_000_00L, foodRow.usualMinor)
        assertEquals(2_500_00L, foodRow.spentMinor)

        val usualMonth = MonthInsights.usualMonthTotal(all, today)!!
        val notable = MonthInsights.notable(comparisons, usualMonth)
        assertEquals(food, notable.first().categoryId)
        // Rent is fixed and never compared.
        assertTrue(comparisons.none { it.categoryId == rent })
    }

    @Test
    fun spendingInLineWithUsualIsQuiet() {
        val today = LocalDate.of(2026, 12, 10)
        val thisMonth = (1..10).map { d -> MonthInsights.Expense(food, 105_00, today.withDayOfMonth(d)) }
        val all = history(today) + thisMonth
        val notable = MonthInsights.notable(MonthInsights.compareWithUsual(all, today), MonthInsights.usualMonthTotal(all, today)!!)
        assertTrue(notable.toString(), notable.isEmpty())
    }

    @Test
    fun noComparisonWithoutTwoMonthsOfHistory() {
        val today = LocalDate.of(2026, 12, 10)
        val expenses = listOf(
            MonthInsights.Expense(food, 100, LocalDate.of(2026, 11, 1)),
            MonthInsights.Expense(food, 900, today),
        )
        assertTrue(MonthInsights.compareWithUsual(expenses, today).isEmpty())
    }

    @Test
    fun forecastMatchesUsualMonthWhenOnTrack() {
        val today = LocalDate.of(2026, 12, 10)
        val thisMonth = (1..10).map { d -> MonthInsights.Expense(food, 100_00, today.withDayOfMonth(d)) } +
            MonthInsights.Expense(rent, 10_000_00, today.withDayOfMonth(5), fixed = true)
        val forecast = MonthInsights.forecast(history(today) + thisMonth, today)!!
        // Usual December-like month: 31 × 100 + 10,000 + 3,000 = 16,100.
        val expected = 31 * 100_00L + 10_000_00L + 3_000_00L
        val error = kotlin.math.abs(forecast.projectedMinor - expected).toDouble() / expected
        assertTrue("projected ${forecast.projectedMinor} vs $expected", error < 0.05)
        assertEquals(21, forecast.daysLeft)
    }

    @Test
    fun forecastCountsUpcomingBillsOnce() {
        val today = LocalDate.of(2026, 12, 3)
        // Rent not paid yet; a rent bill is due on the 5th. History also has rent after day 3.
        val thisMonth = (1..3).map { d -> MonthInsights.Expense(food, 100_00, today.withDayOfMonth(d)) }
        val withBill = MonthInsights.forecast(
            history(today) + thisMonth,
            today,
            upcomingBills = listOf(MonthInsights.UpcomingBill(10_000_00, fixed = true)),
        )!!
        val withoutBill = MonthInsights.forecast(history(today) + thisMonth, today)!!
        assertEquals(withoutBill.projectedMinor, withBill.projectedMinor)
        assertTrue(withBill.expectedBillsMinor >= 10_000_00)
    }

    @Test
    fun oneOffPurchaseIsNotExtrapolated() {
        val today = LocalDate.of(2026, 12, 4)
        val thisMonth = (1..4).map { d -> MonthInsights.Expense(food, 100_00, today.withDayOfMonth(d)) } +
            MonthInsights.Expense(shopping, 50_000_00, today.withDayOfMonth(2))
        val forecast = MonthInsights.forecast(history(today) + thisMonth, today)!!
        // The laptop counts once, not 31/4 times.
        assertTrue(forecast.projectedMinor < 50_000_00 + 20_000_00)
    }

    @Test
    fun noForecastEarlyWithoutHistory() {
        val today = LocalDate.of(2026, 12, 4)
        assertNull(MonthInsights.forecast(listOf(MonthInsights.Expense(food, 100, today)), today))
        val later = LocalDate.of(2026, 12, 10)
        val f = MonthInsights.forecast((1..10).map { MonthInsights.Expense(food, 100_00, later.withDayOfMonth(it)) }, later)!!
        assertEquals(31 * 100_00L, f.projectedMinor)
    }

    @Test
    fun budgetCodecRoundTrips() {
        val map = mapOf(3L to 4_000_00L, 1L to 500_00L)
        val encoded = CategoryBudgetCodec.encode(map)
        assertEquals("1:50000,3:400000", encoded)
        assertEquals(map, CategoryBudgetCodec.decode(encoded))
        assertEquals(mapOf(1L to 5L), CategoryBudgetCodec.decode("1:5,bad,2:0,x:9,4:-3"))
        assertTrue(CategoryBudgetCodec.decode(null).isEmpty())
    }
}
