package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TripSettlementEngineTest {

    @Test
    fun `settling 7k on 14k zostel split reduces expense to 7k with zero income rows`() {
        val zostel = TransactionEntity(
            id = 10L,
            accountId = 1L,
            categoryId = 2L,
            type = TransactionType.EXPENSE,
            amountMinor = 1400000L, // ₹14,000
            dateEpochDay = LocalDate.of(2026, 11, 15).toEpochDay(),
            createdAtMillis = 1000L,
            description = "Zostel booking",
            tripTag = "Manali",
            excludeFromBudget = true,
            tripSplitWith = "Rahul",
            tripOwedMinor = 700000L, // ₹7,000
            tripSplitShares = null, // Also verify legacy null shares path
        )

        val res = TripSettlementEngine.applySettlementAllocation(
            tripExpenses = listOf(zostel),
            memberName = "Rahul",
            settleAmountMinor = 700000L,
        )

        assertEquals(700000L, res.appliedMinor)
        assertEquals(0L, res.unappliedMinor)
        assertEquals(1, res.updatedTransactions.size)

        val updated = res.updatedTransactions.first()
        assertEquals(700000L, updated.amountMinor) // Expense is now ₹7,000
        assertEquals(0L, updated.tripOwedMinor)
        assertEquals(700000L, updated.tripSettledMinor)
        assertEquals("Rahul=700000", updated.tripSettledShares)
        assertEquals("Rahul=700000", updated.tripSplitShares)
    }

    @Test
    fun `settling one member in 3-way split leaves other member owed intact`() {
        val hotel = TransactionEntity(
            id = 20L,
            accountId = 1L,
            categoryId = 2L,
            type = TransactionType.EXPENSE,
            amountMinor = 2100000L, // ₹21,000 (₹7k each)
            dateEpochDay = LocalDate.of(2026, 11, 16).toEpochDay(),
            createdAtMillis = 2000L,
            description = "Resort",
            tripTag = "Goa",
            excludeFromBudget = true,
            tripSplitWith = "Rahul,Priya",
            tripOwedMinor = 1400000L,
            tripSplitShares = "Rahul=700000;Priya=700000",
        )

        val res = TripSettlementEngine.applySettlementAllocation(
            tripExpenses = listOf(hotel),
            memberName = "rahul",
            settleAmountMinor = 700000L,
        )

        val updated = res.updatedTransactions.single()
        assertEquals(1400000L, updated.amountMinor)
        assertEquals(700000L, updated.tripOwedMinor)
        assertEquals(700000L, updated.tripSettledMinor)

        val remaining = TripSettlementEngine.remainingMemberShares(
            type = updated.type,
            tripOwedMinor = updated.tripOwedMinor,
            tripSettledMinor = updated.tripSettledMinor,
            tripSplitWith = updated.tripSplitWith,
            tripSplitShares = updated.tripSplitShares,
            tripPaidBy = updated.tripPaidBy,
            tripSettledShares = updated.tripSettledShares,
        )
        assertEquals(null, remaining["Rahul"])
        assertEquals(700000L, remaining["Priya"])
    }

    @Test
    fun `partial settlement allocates FIFO across multiple trip expenses`() {
        val exp1 = TransactionEntity(
            id = 1L,
            accountId = 1L,
            categoryId = 1L,
            type = TransactionType.EXPENSE,
            amountMinor = 600000L, // ₹6,000 (₹3k owed)
            dateEpochDay = LocalDate.of(2026, 11, 10).toEpochDay(),
            createdAtMillis = 100L,
            description = "Cab",
            tripTag = "Goa",
            tripSplitWith = "Ananya",
            tripOwedMinor = 300000L,
            tripSplitShares = "Ananya=300000",
        )
        val exp2 = TransactionEntity(
            id = 2L,
            accountId = 1L,
            categoryId = 1L,
            type = TransactionType.EXPENSE,
            amountMinor = 800000L, // ₹8,000 (₹4k owed)
            dateEpochDay = LocalDate.of(2026, 11, 11).toEpochDay(),
            createdAtMillis = 200L,
            description = "Dinner",
            tripTag = "Goa",
            tripSplitWith = "Ananya",
            tripOwedMinor = 400000L,
            tripSplitShares = "Ananya=400000",
        )

        val res = TripSettlementEngine.applySettlementAllocation(
            tripExpenses = listOf(exp2, exp1),
            memberName = "Ananya",
            settleAmountMinor = 500000L, // ₹5,000 settled
        )

        assertEquals(500000L, res.appliedMinor)
        assertEquals(0L, res.unappliedMinor)
        assertEquals(2, res.updatedTransactions.size)
        // exp1 fully settled (₹6k -> ₹3k)
        assertEquals(300000L, res.updatedTransactions[0].amountMinor)
        assertEquals(0L, res.updatedTransactions[0].tripOwedMinor)
        // exp2 partially settled (₹8k -> ₹6k, ₹2k still owed)
        assertEquals(600000L, res.updatedTransactions[1].amountMinor)
        assertEquals(200000L, res.updatedTransactions[1].tripOwedMinor)
    }

    @Test
    fun `settling a single selected expense leaves other expenses for same member untouched`() {
        val food = TransactionEntity(
            id = 102L,
            accountId = 1L,
            categoryId = 1L,
            type = TransactionType.EXPENSE,
            amountMinor = 20000L, // ₹200 total, ₹100 Rayan
            dateEpochDay = LocalDate.of(2026, 11, 12).toEpochDay(),
            createdAtMillis = 200L,
            description = "Food",
            tripTag = "Goa",
            tripSplitWith = "Rayan",
            tripOwedMinor = 10000L,
            tripSplitShares = "Rayan=10000",
        )

        val res = TripSettlementEngine.applySettlementAllocation(
            tripExpenses = listOf(food),
            memberName = "Rayan",
            settleAmountMinor = 10000L,
        )

        assertEquals(10000L, res.appliedMinor)
        val updatedFood = res.updatedTransactions.single()
        assertEquals(10000L, updatedFood.amountMinor) // ₹200 -> ₹100
        assertEquals(0L, updatedFood.tripOwedMinor)
        assertEquals(10000L, updatedFood.tripSettledMinor)

        val reverted = TripSettlementEngine.revertMemberSettlement(updatedFood, "Rayan")!!
        assertEquals(20000L, reverted.amountMinor)
        assertEquals(10000L, reverted.tripOwedMinor)
        assertEquals(0L, reverted.tripSettledMinor)
        assertEquals(null, reverted.tripSettledShares)
    }
}
