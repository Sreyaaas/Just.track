package com.justtrack.app.domain

import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.domain.TripCategoryBreakdown
import com.justtrack.app.domain.TripMemberBalance
import com.justtrack.app.domain.TripSummary
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.datetime.LocalDate

class TripSummaryFormatterTest {

    private val start = LocalDate.of(2026, 12, 12)

    private fun trip() = TripSummary(
        tripEntity = TripEntity(name = "Goa"),
        tripName = "Goa",
        totalSpentMinor = 900_00L,
        yourNetSpentMinor = 300_00L,
        totalOwedToYouMinor = 600_00L,
        dailyAverageMinor = 450_00L,
        entryCount = 3,
        startDate = start,
        endDate = start.plusDays(1),
        members = listOf("Priya", "Rahul"),
        budgetMinor = null,
        memberBalances = listOf(
            TripMemberBalance("Priya", 300_00L, 0L, emptyList()),
            TripMemberBalance("Rahul", 300_00L, 0L, emptyList()),
        ),
        dailySpendBars = listOf(start to 600_00L, start.plusDays(1) to 300_00L),
        biggestExpense = null,
        categories = listOf(TripCategoryBreakdown("Food", null, 0xFF000000, 900_00L, 1f)),
        transactions = emptyList(),
        group = TripGroup(
            listOf(
                TripStand("", 900_00L, 300_00L, 600_00L),
                TripStand("Priya", 0L, 300_00L, -300_00L),
                TripStand("Rahul", 0L, 300_00L, -300_00L),
            ),
        ),
    )

    @Test
    fun includesTotalsDaysAndSettlements() {
        val text = TripSummaryFormatter.buildWhatsAppSummary(trip(), "INR")
        assertTrue(text, text.contains("*Goa*"))
        assertTrue(text, text.contains("Day 1"))
        assertTrue(text, text.contains("Day 2"))
        assertTrue(text, text.contains("Priya pays me"))
        assertTrue(text, text.contains("Rahul pays me"))
        assertTrue(text, text.contains("Food"))
    }

    @Test
    fun listsEveryonesSpendAndWhereToPay() {
        val text = TripSummaryFormatter.buildWhatsAppSummary(trip(), "INR", payTo = { if (it.isEmpty()) "me@upi" else null })
        assertTrue(text, text.contains("- Me: "))
        assertTrue(text, text.contains("- Rahul: "))
        assertTrue(text, text.lines().count { it.contains("pays me") && it.endsWith("(me@upi)") } == 2)
    }

    @Test
    fun maskedSummaryHidesAmounts() {
        val text = TripSummaryFormatter.buildWhatsAppSummary(trip(), "INR", masked = true)
        assertFalse(text, text.contains("900"))
        assertFalse(text, text.contains("300"))
    }
}
