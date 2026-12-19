package com.justtrack.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeIdsTest {
    @Test
    fun `every kind has its own million`() {
        val bases = NoticeIds.all
        assertEquals("two kinds share a range", bases.size, bases.toSet().size)
        bases.forEach { a -> bases.filter { it != a }.forEach { b -> assertTrue("$a and $b overlap", kotlin.math.abs(a - b) >= 1_000_000) } }
        assertTrue(bases.all { it + 999_999 < NoticeIds.CARD_KINDS })
    }

    @Test
    fun `an item number stays inside its kind`() {
        listOf(0L, 7L, 999_999L, 1_000_000L, Long.MAX_VALUE, 1_734_567_890_123L).forEach {
            val id = NoticeIds.of(NoticeIds.LIST, it)
            assertTrue("$it gave $id", id in NoticeIds.LIST until NoticeIds.LIST + 1_000_000)
        }
        assertTrue(SettleUpReminders.notificationId("Asha") in NoticeIds.SETTLE_UP until NoticeIds.SETTLE_UP + 1_000_000)
    }
}
