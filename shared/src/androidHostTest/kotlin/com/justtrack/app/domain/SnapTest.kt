package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SnapTest {
    private val today = LocalDate.of(2026, 12, 22).toEpochDay()
    private fun logged(rupees: Int, ago: Long, type: TransactionType = TransactionType.EXPENSE) = TransactionEntity(accountId = 1, type = type, amountMinor = rupees * 100L, dateEpochDay = today - ago)

    @Test
    fun `each thing goes where it belongs`() {
        val found = Snap.read(
            "Here you go:\n\nKind: paid\nName: Swiggy\nAmount: ₹1,240.50\nDate: 2026-12-20\nCategory: Food\n\n**Kind:** promise\nName: Send Asha the form\nWho: Asha\nDate: 2026-12-24\nTime: 18:30\n\nKind: coupon\nName: 20% off\nWho: Myntra\nCode: NEW20\n\nKind: paid\nName: No amount",
            today,
        )
        assertEquals(listOf(Snap.Kind.PAID, Snap.Kind.PROMISE, Snap.Kind.COUPON), found.map { it.kind })
        assertEquals(124_050L to today - 2, found[0].amountMinor to found[0].day)
        assertEquals(18 * 60 + 30, found[1].minute)
        assertEquals("NEW20", found[2].code)
        assertTrue(Snap.read("I can't open the picture.", today).isEmpty())
    }

    @Test
    fun `a payment can't be in the future`() =
        assertNull(Snap.read("Kind: paid\nName: Tea\nAmount: 20\nDate: 2027-01-05", today).single().day)

    @Test
    fun `payments already logged are spotted, one entry for each`() {
        fun paid(rupees: Int, ago: Long, kind: Snap.Kind = Snap.Kind.PAID) = Snap.Found(kind, "x", rupees * 100L, today - ago)
        val found = listOf(paid(20, 1), paid(20, 1), paid(300, 3), paid(500, 0), paid(500, 0, Snap.Kind.RECEIVED))
        assertEquals(setOf(0, 2, 3), Snap.alreadyHere(found, listOf(logged(20, 1), logged(300, 4), logged(500, 0)), today))
    }

    @Test
    fun `the exact day wins over the day beside it`() {
        val found = listOf(Snap.Found(Snap.Kind.PAID, "a", 2000, today - 1), Snap.Found(Snap.Kind.PAID, "b", 2000, today))
        assertEquals(setOf(1), Snap.alreadyHere(found, listOf(logged(20, 0)), today))
    }
}
