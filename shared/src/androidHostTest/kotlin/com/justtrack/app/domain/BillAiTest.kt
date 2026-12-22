package com.justtrack.app.domain

import com.justtrack.app.data.local.BillingCycle
import com.justtrack.app.data.local.RecurringBillEntity
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BillAiTest {
    private val today = LocalDate.of(2026, 12, 22).toEpochDay()

    @Test
    fun `bills are read, and an old date is moved to the next one`() {
        val found = BillAi.read("Bill: Netflix\nAmount: ₹199\nEvery: month\nNext: 2026-10-31\nType: subscription\n\nBill: Term insurance\nAmount: 12,400\nEvery: year\nNext: \nType: bill\n\nBill: Mystery\nAmount: not shown", today)
        assertEquals(2, found.size)
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), found[0].nextDay)
        assertEquals(BillingCycle.YEARLY, found[1].cycle)
        assertFalse(found[1].subscription)
        assertEquals(LocalDate.of(2027, 12, 22).toEpochDay(), BillAi.entity(found[1], today, "INR", 1, null).nextDueEpochDay)
    }

    @Test
    fun `asking for savings keeps the number and notes at home`() {
        val prompt = BillAi.savePrompt(listOf(RecurringBillEntity(name = "Jio", amountMinor = 349_00, nextDueEpochDay = today, validityDays = 28, rechargeNumber = "9876543210", notes = "mum's phone")))
        assertTrue("Jio" in prompt && "every 28 days" in prompt)
        assertFalse("98765" in prompt || "mum" in prompt)
        assertEquals(listOf(BillAi.Saving("Go yearly on Spotify", "₹1,189 a year.", 20_00)), BillAi.readSavings("Idea: Go yearly on Spotify\nHow: ₹1,189 a year.\nSaves: 20"))
    }

    @Test
    fun `a price change is noticed once it's paid`() {
        fun paid(rupees: Int, ago: Long) = TransactionEntity(accountId = 1, type = TransactionType.EXPENSE, amountMinor = rupees * 100L, dateEpochDay = today - ago)
        assertEquals(199_00L to today - 30, BillAi.priceBefore(listOf(paid(199, 60), paid(249, 0), paid(249, 30))))
        assertNull(BillAi.priceBefore(listOf(paid(199, 60), paid(199, 30))))
    }
}
