package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderIssueTest {
    private val day = { d: Long -> "day $d" }

    @Test
    fun `a cancelled food order expects its refund in 3 days and says so`() {
        val r = Returns.fromOrder(ReturnKind.CANCELLED, 1, "Biryani", "Swiggy", 35000, "INR", 100, 100, emptyList(), 7, 1)
        assertEquals(ReturnStage.REQUESTED, r.stage)
        assertEquals(3, r.refundDays)
        assertEquals(103L, r.refundDueEpoch)
        assertEquals("Cancelled · refund due day 103", r.tag(100, day))
        assertEquals("Cancelled · refund late", r.tag(105, day))
        val done = Returns.move(r, ReturnStage.REFUNDED, 102).copy(refundedMinor = 35000)
        assertEquals("Cancelled · refunded", done.tag(102, day))
    }

    @Test
    fun `a replacement is never a late refund and counts no money coming`() {
        val r = Returns.fromOrder(ReturnKind.REPLACEMENT, 2, "Earbuds", "Amazon", 199900, "INR", 100, 100, emptyList(), 8, 1)
        assertEquals(0L, r.refundLate(200))
        assertEquals("Replacement asked", r.tag(200, day))
        assertEquals(0L, Returns.summary(listOf(r), 0).waitingMinor)
        assertEquals("Replaced", Returns.move(r, ReturnStage.REPLACED, 110).tag(110, day))
    }
}
