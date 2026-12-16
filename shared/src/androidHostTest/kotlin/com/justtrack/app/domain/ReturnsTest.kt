package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReturnsTest {
    private val today = 20_000L
    private fun shoes(store: String = "Decathlon Whitefield", past: List<ReturnItem> = emptyList()) =
        Returns.start(1, "Running shoes", store, 3_999_00, "INR", today - 5, today - 5, past)

    @Test
    fun `a new return takes the shop's usual window, and anywhere else gets 7 days`() {
        val r = shoes()
        assertEquals(90, r.windowDays)
        assertEquals(85L, r.daysLeft(today))
        assertEquals(ReturnStage.DECIDING, r.stage)
        assertEquals(7, Returns.start(2, "Lamp", "Corner shop", 500_00, "INR", today, today, emptyList()).windowDays)
        assertEquals(RefundWay.STORE_CREDIT, Returns.policyFor("Zara Phoenix").way)
    }

    @Test
    fun `stages keep their history and the refund falls due after it's sent`() {
        val sent = Returns.move(Returns.move(shoes(), ReturnStage.REQUESTED, today), ReturnStage.SENT, today + 2)
        assertEquals(listOf(ReturnStage.DECIDING, ReturnStage.REQUESTED, ReturnStage.SENT), sent.history.map { it.stage })
        assertEquals(today + 9, sent.refundDueEpoch)
        assertEquals(0L, sent.refundLate(today + 9))
        assertEquals(3L, sent.refundLate(today + 12))
        assertTrue(Returns.move(sent, ReturnStage.SENT, today + 5) === sent)
    }

    @Test
    fun `nudges for a closing window, a pickup tomorrow and a late refund`() {
        val closing = Returns.start(3, "Shirt", "Myntra", 999_00, "INR", today - 12, today - 12, emptyList()) // 14 days
        val pickup = Returns.move(shoes(), ReturnStage.REQUESTED, today).copy(pickupEpochDay = today + 1)
        val late = Returns.move(Returns.move(shoes().copy(id = 9), ReturnStage.REQUESTED, today - 20), ReturnStage.SENT, today - 15)
        val done = Returns.move(late.copy(id = 10), ReturnStage.REFUNDED, today)
        val nudges = Returns.nudges(listOf(closing, pickup, late, done), today)
        assertEquals(listOf(Returns.Nudge.Kind.WINDOW_CLOSING, Returns.Nudge.Kind.PICKUP_TOMORROW, Returns.Nudge.Kind.REFUND_LATE), nudges.map { it.kind })
        assertEquals("2 days left to return Shirt", nudges[0].text)
        assertEquals(8L, nudges[2].days)
    }

    @Test
    fun `refund times are learned from your own returns at a shop`() {
        fun refunded(id: Long, took: Long) = Returns.move(Returns.move(shoes().copy(id = id), ReturnStage.SENT, today), ReturnStage.REFUNDED, today + took)
        val past = listOf(refunded(1, 3), refunded(2, 4), refunded(3, 12))
        assertEquals(4, Returns.learnedRefundDays("decathlon whitefield", past))
        assertNull(Returns.learnedRefundDays("Decathlon Whitefield", past.take(1)))
        assertEquals(4, shoes(past = past).refundDays)
    }

    @Test
    fun `summary counts money waiting, refunded this year and what was lost`() {
        val waiting = Returns.move(shoes(), ReturnStage.SENT, today)
        val back = Returns.move(shoes().copy(id = 2), ReturnStage.REFUNDED, today).copy(refundedMinor = 3_899_00)
        val kept = Returns.move(shoes().copy(id = 3), ReturnStage.KEPT, today)
        val s = Returns.summary(listOf(waiting, back, kept), today - 100)
        assertEquals(3_999_00L, s.waitingMinor)
        assertEquals(1, s.openCount)
        assertEquals(3_899_00L, s.refundedThisYearMinor)
        assertEquals(100_00L, s.lostMinor)
        assertEquals(1, s.keptCount)
    }

    @Test
    fun `saved and read back, and a support message ready to send`() {
        val r = Returns.move(shoes(), ReturnStage.SENT, today).copy(orderId = "DEC123")
        assertEquals(listOf(r), Returns.decode(Returns.encode(listOf(r))))
        assertTrue(Returns.decode("nope").isEmpty())
        val msg = Returns.chaser(r, today + 10, { "day $it" })
        assertTrue(msg, msg.contains("order DEC123") && msg.contains("on day $today") && msg.contains("3 days past"))
    }
}
