package com.justtrack.app.domain

import com.justtrack.app.shared.SplitMode
import com.justtrack.app.shared.Splits
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendPaidSplitTest {
    @Test
    fun `equal shares always add up to the bill`() {
        val random = Random(7)
        repeat(500) {
            val total = random.nextLong(10, 5_000_000)
            val people = listOf("Asha", "Ravi", "Meera", "Dev", "Tara").take(random.nextInt(1, 6))
            val meIn = random.nextBoolean()
            val plan = FriendPaidSplit.plan(total, people, meIn, TripSplitMode.EQUAL)
            assertTrue(plan.valid)
            assertEquals(total, plan.mineMinor + plan.others.values.sum())
            assertEquals(!meIn, plan.mineMinor == 0L)
            assertTrue(FriendPaidSplit.isComplete(total, plan.mineMinor, TripSplitCodec.encodeShares(plan.others)))
            assertEquals(TripSplitMode.EQUAL, FriendPaidSplit.modeOf(total, plan.mineMinor, plan.others, "Ravi"))
        }
    }

    @Test
    fun `custom shares must add up`() {
        val amounts = mapOf("Asha" to 30_000L, "Ravi" to 10_000L)
        val short = FriendPaidSplit.plan(60_000, listOf("Asha", "Ravi"), true, TripSplitMode.CUSTOM, amounts, 15_000)
        assertFalse(short.valid)
        assertEquals(5_000, short.leftMinor)
        assertTrue(FriendPaidSplit.plan(60_000, listOf("Asha", "Ravi"), true, TripSplitMode.CUSTOM, amounts, 20_000).valid)
        assertFalse(FriendPaidSplit.plan(60_000, emptyList(), false, TripSplitMode.EQUAL).valid)
    }

    @Test
    fun `a bill can leave you out`() {
        val plan = Splits.plan(90_000, listOf("Asha", "Meera"), "Ravi", SplitMode.EQUAL, emptyList(), 0, inTrip = true, meIn = false)
        assertEquals(0, plan.owedMinor)
        assertEquals("Asha,Meera", plan.splitWith)
        assertEquals("Ravi", plan.paidBy)
        assertEquals(90_000, TripSplitCodec.decodeShares(plan.shares).values.sum())
    }

    @Test
    fun `the iPhone form keeps everyone for an equal split and only yours for a custom one`() {
        val equal = Splits.plan(40_000, listOf("Asha"), "Ravi", SplitMode.EQUAL, emptyList(), 0, inTrip = true)
        assertEquals(40_000, equal.owedMinor + TripSplitCodec.decodeShares(equal.shares).values.sum())
        assertEquals(setOf("Asha", "Ravi"), TripSplitCodec.decodeShares(equal.shares).keys)

        val custom = Splits.plan(40_000, listOf("Asha"), "Ravi", SplitMode.CUSTOM, emptyList(), 12_000, inTrip = true)
        assertTrue(custom.valid)
        assertEquals(12_000, custom.owedMinor)
        assertEquals("", custom.shares)
    }

    @Test
    fun `an old bill opens the way it was entered`() {
        assertEquals(TripSplitMode.EQUAL, FriendPaidSplit.modeOf(40_000, 20_000, emptyMap(), "Ravi"))
        assertEquals(TripSplitMode.CUSTOM, FriendPaidSplit.modeOf(40_000, 10_000, emptyMap(), "Ravi"))
        assertEquals(TripSplitMode.FULL_FOR_THEM, FriendPaidSplit.modeOf(40_000, 40_000, emptyMap(), "Ravi"))
        assertFalse(FriendPaidSplit.isComplete(40_000, 20_000, null))
        assertTrue(FriendPaidSplit.isComplete(40_000, 40_000, null))
    }
}
