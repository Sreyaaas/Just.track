package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitPaidTest {

    private fun bill(trip: String? = null) = TransactionEntity(
        id = 7L, accountId = 1L, categoryId = 2L, type = TransactionType.EXPENSE,
        amountMinor = 26000L, dateEpochDay = 20000L, createdAtMillis = 1L, description = "Udipi · split 4 ways",
        tripTag = trip, tripSplitWith = "Karmanya,Reuben,Swedha", tripOwedMinor = 19499L,
        tripSplitShares = TripSplitCodec.encodeShares(mapOf("Karmanya" to 6500L, "Reuben" to 6500L, "Swedha" to 6499L)),
    )

    @Test
    fun `marking someone paid takes their share off what's owed and back off your spend`() {
        val paid = SplitPaid.mark(bill(), "karmanya", paid = true)!!
        assertEquals(12999L, paid.tripOwedMinor)
        assertEquals(19500L, paid.amountMinor)
        assertEquals(setOf("Karmanya"), SplitPaid.paidOn(paid))
        assertTrue(SplitPaid.hasPaid(paid, "Karmanya"))
    }

    @Test
    fun `undo puts the share back exactly`() {
        val start = bill()
        val undone = SplitPaid.mark(SplitPaid.mark(start, "Karmanya", true)!!, "Karmanya", false)!!
        assertEquals(start.amountMinor, undone.amountMinor)
        assertEquals(start.tripOwedMinor, undone.tripOwedMinor)
        assertEquals(0L, undone.tripSettledMinor)
        assertTrue(SplitPaid.paidOn(undone).isEmpty())
    }

    @Test
    fun `works on trip entries too, and twice changes nothing`() {
        val once = SplitPaid.mark(bill(trip = "Goa"), "Reuben", true)!!
        assertNull(SplitPaid.mark(once, "Reuben", true))
        assertNull(SplitPaid.mark(bill(), "Someone else", true))
        assertNull(SplitPaid.mark(bill(), "Reuben", false))
        assertFalse(SplitPaid.hasPaid(once, "Swedha"))
    }
}
