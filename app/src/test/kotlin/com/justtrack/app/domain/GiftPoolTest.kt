package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GiftPoolTest {

    private fun row(
        note: String,
        amount: Long,
        shares: Map<String, Long>,
        settled: Map<String, Long> = emptyMap(),
        trip: String? = null,
    ) = TransactionDetailRow(
        id = 7, accountId = 1, accountName = "Cash", categoryId = null, categoryName = null,
        categoryIconKey = null, categoryColorHex = null, type = TransactionType.EXPENSE,
        transferAccountId = null, transferAccountName = null,
        amountMinor = amount - settled.values.sum(), currency = "INR", dateEpochDay = 20_800, createdAtMillis = 1,
        description = note, tripTag = trip, tripSplitWith = shares.keys.joinToString(","),
        tripOwedMinor = shares.values.sum() - settled.values.sum(), tripSplitShares = TripSplitCodec.encodeShares(shares),
        tripSettledMinor = settled.values.sum(), tripSettledShares = TripSplitCodec.encodeShares(settled),
    )

    @Test
    fun splitsEvenlyWithMeIn() {
        // ₹1,000 between three friends and me: ₹250 each, I'm not listed because I don't owe myself.
        assertEquals(mapOf("Anu" to 25_000L, "Ravi" to 25_000L, "Sam" to 25_000L), GiftPool.split(1_00_000, listOf("Anu", "Ravi", "Sam"), includeMe = true))
    }

    @Test
    fun oddPaiseGoToMeOrTheFirstFriends() {
        assertEquals(mapOf("Anu" to 33_333L, "Ravi" to 33_333L), GiftPool.split(1_00_000, listOf("Anu", "Ravi"), includeMe = true))
        assertEquals(mapOf("Anu" to 33_334L, "Ravi" to 33_333L, "Sam" to 33_333L), GiftPool.split(1_00_000, listOf("Anu", "Ravi", "Sam"), includeMe = false))
        assertEquals(emptyMap<String, Long>(), GiftPool.split(1_00_000, listOf(" ", ""), includeMe = true))
        assertEquals(1, GiftPool.split(1_00_000, listOf("Anu", "anu"), includeMe = false).size)
    }

    @Test
    fun readsWhoHasPaid() {
        val pool = GiftPool.fromRow(
            row(GiftPool.note("Riya's birthday"), 3_00_000, mapOf("Anu" to 75_000L, "Ravi" to 75_000L, "Sam" to 75_000L), settled = mapOf("Ravi" to 75_000L)),
        )!!
        assertEquals("Riya's birthday", pool.name)
        assertEquals(3_00_000L, pool.totalMinor)
        assertEquals(75_000L, pool.collectedMinor)
        assertEquals(2_25_000L, pool.owedMinor)
        assertEquals(listOf(false, true, false), pool.members.map { it.paid })
        assertFalse(pool.complete)
    }

    @Test
    fun onlyPoolsCount() {
        assertNull(GiftPool.fromRow(row("Dinner", 1_000, mapOf("Anu" to 500L))))
        assertNull(GiftPool.fromRow(row(GiftPool.note("Trip gift"), 1_000, mapOf("Anu" to 500L), trip = "Goa")))
        val done = GiftPool.fromRow(row(GiftPool.note("Mug"), 1_000, mapOf("Anu" to 500L), settled = mapOf("Anu" to 500L)))!!
        assertTrue(done.complete)
    }
}
