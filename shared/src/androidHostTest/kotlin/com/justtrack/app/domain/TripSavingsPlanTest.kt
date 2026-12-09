package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripSavingsPlanTest {

    private val today = LocalDate.of(2026, 12, 8)

    @Test
    fun `goa trip by march needs a daily amount`() {
        // ₹30,000 goal, nothing saved yet, trip starts 1 Mar 2027: 83 days to save.
        val plan = TripSavingsPlan(3_000_000, 0, LocalDate.of(2027, 3, 1), today)
        assertEquals(83, plan.daysLeft)
        assertEquals(36_145L, plan.perDayMinor) // ₹361.45, rounded up
        assertEquals(253_013L, plan.perWeekMinor)
    }

    @Test
    fun `saving the daily amount every day reaches the goal`() {
        val plan = TripSavingsPlan(1_000_000, 123_400, LocalDate.of(2027, 1, 1), today)
        val total = plan.savedMinor + plan.perDayMinor!! * plan.daysLeft!!
        assertTrue(total >= plan.goalMinor)
    }

    @Test
    fun `reached goal needs nothing more`() {
        val plan = TripSavingsPlan(500_000, 520_000, LocalDate.of(2027, 1, 1), today)
        assertTrue(plan.reached)
        assertEquals(0L, plan.remainingMinor)
        assertNull(plan.perDayMinor)
        assertEquals(1f, plan.progress)
    }

    @Test
    fun `no date means no pace`() {
        val plan = TripSavingsPlan(500_000, 100_000, null, today)
        assertNull(plan.daysLeft)
        assertNull(plan.perDayMinor)
        assertFalse(plan.outOfTime)
    }

    @Test
    fun `date reached without the full amount is out of time`() {
        val plan = TripSavingsPlan(500_000, 100_000, today, today)
        assertTrue(plan.outOfTime)
        assertNull(plan.perDayMinor)
        assertEquals(400_000L, plan.remainingMinor)
    }

    @Test
    fun `within a week the weekly amount is everything left`() {
        val plan = TripSavingsPlan(100_000, 40_000, today.plusDays(3), today)
        assertEquals(60_000L, plan.perWeekMinor)
        assertEquals(20_000L, plan.perDayMinor)
    }

    @Test
    fun `own deadline wins over trip start`() {
        val start = LocalDate.of(2027, 3, 1)
        assertEquals(start, TripSavingsPlan.deadline(null, start))
        assertEquals(LocalDate.of(2027, 2, 1), TripSavingsPlan.deadline(LocalDate.of(2027, 2, 1), start))
    }
}
