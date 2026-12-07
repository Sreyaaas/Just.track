package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripSplitAndAnalysisTest {

    @Test
    fun `equal split distributes remainder deterministically`() {
        val (owed, shares) = TripSplitCodec.computeEqualShares(
            totalMinor = 1000L, // ₹10.00 among 3 (you + 2 friends)
            members = listOf("Alice", "Bob"),
            includeSelf = true,
        )
        assertEquals(667L, owed)
        assertEquals(334L, shares["Alice"])
        assertEquals(333L, shares["Bob"])
    }

    @Test
    fun `encode and decode custom shares roundtrips cleanly`() {
        val input = mapOf("Alice" to 125000L, "Bob" to 75000L, "Zero" to 0L)
        val encoded = TripSplitCodec.encodeShares(input)
        val decoded = TripSplitCodec.decodeShares(encoded)
        assertEquals(2, decoded.size)
        assertEquals(125000L, decoded["Alice"])
        assertEquals(75000L, decoded["Bob"])
    }

    @Test
    fun `daily average excludes rent and fixed outliers from core average`() {
        val txs = listOf(
            sampleExpense(1, "PG Rent", 1200000L), // ₹12,000
            sampleExpense(2, "Food", 20000L), // ₹200
            sampleExpense(3, "Transport", 10000L), // ₹100
            sampleExpense(4, "Coffee", 15000L), // ₹150
            sampleExpense(5, "Groceries", 35000L), // ₹350
        )
        val summary = SpendAnalysisHelper.computeDailyAverage(txs, daySpan = 10L, excludeOutliers = true)
        assertEquals(1, summary.excludedCount)
        assertEquals(1200000L, summary.excludedMinor)
        assertEquals(80000L, summary.coreTotalMinor)
        assertEquals(8000L, summary.coreDailyAvgMinor) // ₹80/day instead of ₹1,280/day!
        assertEquals(128000L, summary.rawDailyAvgMinor)
    }

    @Test
    fun `daily average excludes both rent and 50k one-off purchase spike`() {
        val txs = listOf(
            sampleExpense(1, "PG Rent", 1150000L), // ₹11,500
            sampleExpense(2, "Electronics", 5000000L), // ₹50,000
            sampleExpense(3, "Food", 25000L), // ₹250
            sampleExpense(4, "Transport", 15000L), // ₹150
            sampleExpense(5, "Coffee", 10000L), // ₹100
            sampleExpense(6, "Groceries", 30000L), // ₹300
        )
        val summary = SpendAnalysisHelper.computeDailyAverage(txs, daySpan = 10L, excludeOutliers = true)
        assertEquals(2, summary.excludedCount)
        assertEquals(6150000L, summary.excludedMinor)
        assertEquals(80000L, summary.coreTotalMinor)
        assertEquals(8000L, summary.coreDailyAvgMinor) // ₹80/day
    }

    @Test
    fun `currency converter converts foreign minor amounts accurately`() {
        val rate = CurrencyConverter.defaultRate("USD", "INR")
        assertEquals(85.0, rate, 0.01)
        val inrMinor = CurrencyConverter.convertMinor(1000L, rate) // $10.00 -> ₹850.00
        assertEquals(85000L, inrMinor)
    }

    @Test
    fun `custom period window normalizes reversed dates and formats title`() {
        val start = LocalDate.of(2026, 4, 10)
        val end = LocalDate.of(2026, 4, 2)
        val window = PeriodWindow(
            filter = PeriodFilter.CUSTOM,
            anchorDate = start,
            customStartDate = start,
            customEndDate = end,
        )
        assertEquals(end, window.startDate)
        assertEquals(start, window.endDate)
        assertTrue(window.formattedTitle().contains("2 Apr"))
        assertTrue(window.formattedTitle().contains("10 Apr"))
    }

    private fun sampleExpense(id: Long, categoryName: String, amountMinor: Long) = TransactionDetailRow(
        id = id,
        accountId = 1L,
        accountName = "UPI",
        categoryId = id,
        categoryName = categoryName,
        categoryIconKey = null,
        categoryColorHex = null,
        type = TransactionType.EXPENSE,
        transferAccountId = null,
        transferAccountName = null,
        amountMinor = amountMinor,
        currency = "INR",
        dateEpochDay = LocalDate.of(2026, 4, id.toInt()).toEpochDay(),
        createdAtMillis = id,
        description = "",
    )
}
