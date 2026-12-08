package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FriendSettlementEngineTest {

    @Test
    fun fullFriendReimbursementZeroesExpenseAndUndoRestoresIt() {
        val karmanyaTx = TransactionEntity(
            id = 101L,
            accountId = 1L,
            categoryId = 2L,
            type = TransactionType.EXPENSE,
            amountMinor = 82_000L,
            dateEpochDay = 20_400L,
            description = "Karmanya used my card",
            tripTag = null,
            tripSplitWith = "Karmanya",
            tripOwedMinor = 82_000L,
            tripSplitShares = "Karmanya:82000",
        )

        val res = TripSettlementEngine.applySettlementAllocation(
            tripExpenses = listOf(karmanyaTx),
            memberName = "Karmanya",
            settleAmountMinor = 82_000L,
            requireTripTag = false,
        )

        assertEquals(82_000L, res.appliedMinor)
        assertEquals(0L, res.unappliedMinor)
        assertEquals(1, res.updatedTransactions.size)

        val settled = res.updatedTransactions.first()
        assertEquals(0L, settled.amountMinor)
        assertEquals(0L, settled.tripOwedMinor)
        assertEquals(82_000L, settled.tripSettledMinor)

        val reverted = TripSettlementEngine.revertMemberSettlement(settled, "Karmanya")
        assertNotNull(reverted)
        assertEquals(82_000L, reverted!!.amountMinor)
        assertEquals(82_000L, reverted.tripOwedMinor)
        assertEquals(0L, reverted.tripSettledMinor)
    }

    @Test
    fun partialFriendPaybackReducesExpenseByPaidAmount() {
        val tx = TransactionEntity(
            id = 102L,
            accountId = 1L,
            categoryId = 2L,
            type = TransactionType.EXPENSE,
            amountMinor = 100_000L,
            dateEpochDay = 20_400L,
            description = "Dinner split with Rahul",
            tripTag = null,
            tripSplitWith = "Rahul",
            tripOwedMinor = 50_000L,
            tripSplitShares = "Rahul:50000",
        )

        val res = TripSettlementEngine.applySettlementAllocation(
            tripExpenses = listOf(tx),
            memberName = "Rahul",
            settleAmountMinor = 30_000L,
            requireTripTag = false,
        )

        assertEquals(30_000L, res.appliedMinor)
        val updated = res.updatedTransactions.first()
        assertEquals(70_000L, updated.amountMinor)
        assertEquals(20_000L, updated.tripOwedMinor)
        assertEquals(30_000L, updated.tripSettledMinor)
    }
}
