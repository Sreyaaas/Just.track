package com.justtrack.app.domain

import com.justtrack.app.data.TripExtras
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripShareTest {

    private val trip = TripEntity(name = "Goa", membersCsv = "Ravi,Anu", startDateEpochDay = 20_800)
    private val noCategory: (Long?) -> String? = { null }

    // Sreyas's phone: a hotel Sreyas paid, split three ways, and a dinner Ravi paid.
    private val hotel = TransactionEntity(
        id = 1, accountId = 1, type = TransactionType.EXPENSE, amountMinor = 300_000, dateEpochDay = 20_800,
        createdAtMillis = 111, description = "Hotel", tripTag = "Goa",
        tripSplitWith = "Ravi,Anu", tripSplitShares = "Ravi=100000;Anu=100000", tripOwedMinor = 200_000,
    )
    private val dinner = TransactionEntity(
        id = 2, accountId = 1, type = TransactionType.EXPENSE, amountMinor = 90_000, dateEpochDay = 20_801,
        createdAtMillis = 222, description = "Dinner", tripTag = "Goa",
        tripPaidBy = "Ravi", tripSplitWith = "Ravi", tripOwedMinor = 30_000,
    )

    private fun file() = TripShare.export("Sreyas", trip, listOf(hotel, dinner), noCategory)

    /** What Ravi's phone would store after taking everything in [items]. */
    private fun applyAsRavi(items: List<ImportItem>): List<TransactionEntity> = items
        .filter { it.status == ImportStatus.NEW }
        .mapIndexed { i, item ->
            val split = TripShare.toLocal(item.expense, "Ravi")
            TransactionEntity(
                id = 100L + i, accountId = 9, type = TransactionType.EXPENSE, amountMinor = split.amountMinor,
                dateEpochDay = item.expense.dateEpochDay, createdAtMillis = item.expense.key,
                description = item.expense.note, tripTag = "Goa", tripPaidBy = split.tripPaidBy,
                tripSplitWith = split.tripSplitWith, tripSplitShares = split.tripSplitShares, tripOwedMinor = split.tripOwedMinor,
            )
        }

    @Test
    fun `file survives a round trip`() {
        val f = file()
        assertEquals(f, TripShare.decodeOrNull(TripShare.encode(f)))
        assertNull(TripShare.decodeOrNull("""{"hello":1}"""))
        assertNull(TripShare.decodeOrNull("not json"))
    }

    @Test
    fun `export names the sender as payer and lists everyone`() {
        val f = file()
        assertEquals("Sreyas", f.expenses[0].paidBy)
        assertEquals(mapOf("Ravi" to 100_000L, "Anu" to 100_000L, "Sreyas" to 100_000L), f.expenses[0].shares)
        assertEquals("Ravi", f.expenses[1].paidBy)
        assertEquals(mapOf("Sreyas" to 30_000L), f.expenses[1].shares)
        assertEquals(listOf("Ravi", "Anu", "Sreyas"), f.trip.members)
        assertEquals(listOf("Ravi", "Anu"), TripShare.receiverChoices(f))
    }

    @Test
    fun `balances mirror on the other phone`() {
        val f = file()
        val hotelForRavi = TripShare.toLocal(f.expenses[0], "Ravi")
        assertEquals("Sreyas", hotelForRavi.tripPaidBy)
        assertEquals(100_000L, hotelForRavi.tripOwedMinor) // Ravi owes Sreyas his share

        val dinnerForRavi = TripShare.toLocal(f.expenses[1], "Ravi")
        assertNull(dinnerForRavi.tripPaidBy) // Ravi paid it
        assertEquals("Sreyas", dinnerForRavi.tripSplitWith)
        assertEquals(30_000L, dinnerForRavi.tripOwedMinor) // Sreyas owes Ravi
        assertEquals(90_000L, dinnerForRavi.amountMinor)
    }

    @Test
    fun `an expense between others comes along without a share for you`() {
        val f = file()
        val dinnerForAnu = TripShare.toLocal(f.expenses[1], "Anu")
        assertEquals("Ravi", dinnerForAnu.tripPaidBy)
        assertEquals(0L, dinnerForAnu.tripOwedMinor)
        assertEquals("Sreyas=30000", dinnerForAnu.tripSplitShares)
        assertEquals(ImportStatus.NEW, TripShare.plan(f, "Anu", emptyList(), noCategory)[1].status)
    }

    @Test
    fun `importing twice adds nothing the second time`() {
        val f = file()
        val first = TripShare.plan(f, "Ravi", emptyList(), noCategory)
        assertEquals(listOf(ImportStatus.NEW, ImportStatus.NEW), first.map { it.status })
        val after = applyAsRavi(first)
        val second = TripShare.plan(f, "Ravi", after, noCategory)
        assertEquals(listOf(ImportStatus.ALREADY_HERE, ImportStatus.ALREADY_HERE), second.map { it.status })
    }

    @Test
    fun `same day and amount logged separately is flagged, not ticked`() {
        val ravisOwnDinner = dinner.copy(id = 50, createdAtMillis = 999, tripPaidBy = null, tripSplitWith = "Sreyas", tripOwedMinor = 30_000)
        val plan = TripShare.plan(file(), "Ravi", listOf(ravisOwnDinner), noCategory)
        assertEquals(ImportStatus.MAYBE_DUPLICATE, plan[1].status)
        assertEquals(false, plan[1].suggested)
    }

    @Test
    fun `payer's edits come through, your own records are never overwritten`() {
        val after = applyAsRavi(TripShare.plan(file(), "Ravi", emptyList(), noCategory))
        val edited = TripShare.export("Sreyas", trip, listOf(hotel.copy(amountMinor = 330_000, tripSplitShares = "Ravi=110000;Anu=110000", tripOwedMinor = 220_000), dinner), noCategory, extras = TripExtras().expenseSaved("Goa", 111, 500))
        val plan = TripShare.plan(edited, "Ravi", after, noCategory)
        assertEquals(ImportStatus.UPDATED, plan[0].status) // changed after Ravi got it, and Sreyas paid
        assertEquals(true, plan[0].suggested)
        assertEquals(ImportStatus.ALREADY_HERE, plan[1].status) // Ravi paid the dinner, so Ravi's copy stays
    }

    @Test
    fun `settled amounts are added back to the original total`() {
        val partlySettled = hotel.copy(amountMinor = 200_000, tripOwedMinor = 100_000, tripSettledMinor = 100_000, tripSettledShares = "Ravi=100000")
        val f = TripShare.export("Sreyas", trip, listOf(partlySettled), noCategory)
        assertEquals(300_000L, f.expenses.single().totalMinor)
        assertEquals(100_000L, f.expenses.single().shares["Ravi"])
    }

    @Test
    fun `members on the receiving phone leave out the receiver`() {
        assertEquals("Ravi,Anu,Sreyas".split(",").filter { it != "Ravi" }.joinToString(","), TripShare.membersFor(file(), "Ravi", ""))
    }
}
