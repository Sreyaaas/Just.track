package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettleReminderTimesTest {

    // Tuesday 8 Dec 2026
    private val morning = LocalDateTime.of(2026, 12, 8, 9, 30)
    private val lateEvening = LocalDateTime.of(2026, 12, 8, 19, 30)

    @Test
    fun `offers this evening only with time to spare`() {
        assertTrue(SettleReminderTimes.choices(morning).any { it.label == "This evening" })
        assertFalse(SettleReminderTimes.choices(lateEvening).any { it.label == "This evening" })
    }

    @Test
    fun `every choice is in the future`() {
        listOf(morning, lateEvening, LocalDateTime.of(2026, 12, 13, 23, 59)).forEach { now ->
            SettleReminderTimes.choices(now).forEach { assertTrue(it.label, it.at.isAfter(now)) }
        }
    }

    @Test
    fun `today offers only the times still ahead`() {
        val today = morning.date
        assertEquals(listOf(13, 18, 21), SettleReminderTimes.timesOn(today, morning).map { it.hour })
        assertEquals(listOf(21), SettleReminderTimes.timesOn(today, lateEvening).map { it.hour })
        assertEquals(emptyList<Int>(), SettleReminderTimes.timesOn(today, LocalDateTime.of(2026, 12, 8, 20, 57)).map { it.hour })
        assertEquals(4, SettleReminderTimes.timesOn(today.plusDays(1), lateEvening).size)
    }

    @Test
    fun `the picker starts on the next time that makes sense`() {
        assertEquals(LocalDateTime.of(2026, 12, 8, 13, 0), SettleReminderTimes.suggestion(morning))
        assertEquals(LocalDateTime.of(2026, 12, 9, 9, 0), SettleReminderTimes.suggestion(LocalDateTime.of(2026, 12, 8, 22, 0)))
    }

    @Test
    fun `next week is the coming monday morning`() {
        val next = SettleReminderTimes.choices(morning).first { it.label == "Next week" }.at
        assertEquals(LocalDateTime.of(2026, 12, 14, 10, 0), next)
    }

    @Test
    fun `describes the time relative to today`() {
        assertEquals("Tomorrow, 10:00 AM", SettleReminderTimes.describe(LocalDateTime.of(2026, 12, 9, 10, 0), morning))
        assertEquals("Fri, 10:00 AM", SettleReminderTimes.describe(LocalDateTime.of(2026, 12, 11, 10, 0), morning))
        assertEquals("1 Jan, 10:00 AM", SettleReminderTimes.describe(SettleReminderTimes.onDay(LocalDate.of(2027, 1, 1)), morning))
    }
}
