package com.justtrack.app.domain

import com.justtrack.app.data.local.TripEntity
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class FriendBalanceTest {
    private fun trip(name: String, vararg owed: Pair<String, Long>) = TripSummary(
        tripEntity = TripEntity(name = name), tripName = name, totalSpentMinor = 0L, yourNetSpentMinor = 0L, totalOwedToYouMinor = 0L, dailyAverageMinor = 0L,
        entryCount = 0, startDate = null, endDate = null, members = owed.map { it.first }, budgetMinor = null,
        memberBalances = owed.map { (who, minor) -> TripMemberBalance(who, minor, 0L, emptyList()) },
        dailySpendBars = emptyList(), biggestExpense = null, categories = emptyList(), transactions = emptyList(),
    )

    @Test
    fun `everyday and every trip add up to one balance per friend`() {
        val all = FriendBalance.build(
            listOf(SettleUpPerson("Swedha", 50_000L, 0L, emptyList()), SettleUpPerson("Arjun", 0L, 0L, emptyList())),
            listOf(trip("Goa", "swedha " to 20_000L, "Ravi" to -7_000L), trip("Spiti", "Swedha" to -10_000L, "Arjun" to 0L)),
        )
        assertEquals(listOf("Swedha" to 60_000L, "Arjun" to 0L, "Ravi" to -7_000L), all.map { it.name to it.netMinor })
        assertEquals(listOf("Goa", "Spiti"), all[0].trips.map { it.tripName })
        assertTrue(all[1].settled)
    }

    @Test
    fun `two sides that cancel out still need settling`() {
        val one = FriendBalance.build(listOf(SettleUpPerson("Asha", 5_000L, 0L, emptyList())), listOf(trip("Goa", "Asha" to -5_000L))).single()
        assertEquals(0L, one.netMinor)
        assertFalse(one.settled)
    }
}
