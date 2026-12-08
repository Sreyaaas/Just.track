package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatchUpTest {
    private val day = 24L * 60 * 60 * 1000
    private val today = LocalDate.of(2026, 12, 9)

    private fun tx(note: String, rupees: Long, date: LocalDate, category: Long? = 1, trip: String? = null) = TransactionDetailRow(
        id = 0, accountId = 1, accountName = "Cash", categoryId = category, categoryName = "Food",
        categoryIconKey = null, categoryColorHex = null, type = TransactionType.EXPENSE,
        transferAccountId = null, transferAccountName = null, amountMinor = rupees * 100, currency = "INR",
        dateEpochDay = date.toEpochDay(), createdAtMillis = 0, description = note, tripTag = trip,
    )

    @Test
    fun nudgesOnceAfterThreeQuietDays() {
        val logged = 1_000_000L
        assertFalse(CatchUp.shouldNudge(logged, 0, logged + 2 * day))
        assertTrue(CatchUp.shouldNudge(logged, 0, logged + 3 * day))
        // Already nudged for this quiet stretch.
        assertFalse(CatchUp.shouldNudge(logged, logged + 3 * day, logged + 5 * day))
        // Nothing ever logged: no nudge.
        assertFalse(CatchUp.shouldNudge(null, 0, logged))
    }

    @Test
    fun blankDaysRunFromTheDayAfterTheLastEntry() {
        val lastLogged = LocalDate.of(2026, 12, 5).atTime(21, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val days = CatchUp.blankDays(lastLogged, today, ZoneOffset.UTC)
        assertEquals((6..9).map { LocalDate.of(2026, 12, it) }, days)
        val longAgo = LocalDate.of(2026, 10, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(7, CatchUp.blankDays(longAgo, today, ZoneOffset.UTC).size)
    }

    @Test
    fun regularsAreFrequentPlainExpenses() {
        val rows = listOf(
            tx("Chai", 20, today.minusDays(1)),
            tx("chai", 25, today.minusDays(4)),
            tx("Chai", 30, today.minusDays(8)),
            tx("Chai", 20, today.minusDays(12)),
            tx("Metro", 40, today.minusDays(2), category = 2),
            tx("Metro", 40, today.minusDays(3), category = 2),
            tx("Metro", 60, today.minusDays(5), category = 2),
            tx("Dinner", 900, today.minusDays(2)), // only twice
            tx("Dinner", 800, today.minusDays(9)),
            tx("Cab", 300, today.minusDays(2), trip = "Goa"), // trip expenses don't count
            tx("Cab", 300, today.minusDays(3), trip = "Goa"),
            tx("Cab", 300, today.minusDays(4), trip = "Goa"),
            tx("Gym", 500, today.minusDays(100)), // too old
            tx("Gym", 500, today.minusDays(120)),
            tx("Gym", 500, today.minusDays(130)),
        )
        val regulars = CatchUp.regulars(rows, today)
        assertEquals(listOf("Chai", "Metro"), regulars.map { it.name })
        assertEquals(2_500L, regulars[0].amountMinor) // middle of 20, 20, 25, 30
        assertEquals(4, regulars[0].times)
        assertEquals(2L, regulars[1].categoryId)
    }
}
