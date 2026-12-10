package com.justtrack.app.domain

import com.justtrack.app.data.local.TripEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripGlanceTest {
    private val today = LocalDate.of(2026, 12, 10)
    private fun day(offset: Long) = today.plusDays(offset)
    private fun trip(name: String, from: Long?, to: Long? = from) =
        TripEntity(name = name, startDateEpochDay = from?.let { day(it).toEpochDay() }, endDateEpochDay = to?.let { day(it).toEpochDay() }, createdAtMillis = 0L)

    @Test
    fun `status follows the dates`() {
        assertEquals("In 12 days", TripGlance.status(day(12), day(15), today))
        assertEquals("Tomorrow", TripGlance.status(day(1), day(3), today))
        assertEquals("Day 1 of 3", TripGlance.status(today, day(2), today))
        assertEquals("Day 3 of 3", TripGlance.status(day(-2), today, today))
        assertEquals("Day 4", TripGlance.status(day(-3), null, today))
        assertEquals("Ended yesterday", TripGlance.status(day(-4), day(-1), today))
        assertEquals("Ended 4 days ago", TripGlance.status(day(-9), day(-4), today))
        assertEquals("Ended", TripGlance.status(day(-90), day(-80), today))
        assertNull(TripGlance.status(null, null, today))
    }

    @Test
    fun `the trip that matters now is picked`() {
        val now = trip("now", -1, 2)
        val soon = trip("soon", 5, 8)
        val far = trip("far", 40, 44)
        val justEnded = trip("just ended", -9, -4)
        val old = trip("old", -200, -190)
        val all = listOf(old, far, justEnded, soon, now)
        assertEquals("old", TripGlance.pick(all, "OLD", today)?.name)
        assertEquals("now", TripGlance.pick(all, null, today)?.name)
        assertEquals("soon", TripGlance.pick(all - now, null, today)?.name)
        assertEquals("just ended", TripGlance.pick(all - now - soon, null, today)?.name)
        assertEquals("far", TripGlance.pick(listOf(old, far), null, today)?.name)
        assertEquals("old", TripGlance.pick(listOf(old), "deleted trip", today)?.name)
        assertEquals("undated", TripGlance.pick(listOf(trip("undated", null)), null, today)?.name)
        assertNull(TripGlance.pick(emptyList(), null, today))
    }
}
