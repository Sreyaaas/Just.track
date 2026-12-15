package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillDraftTest {
    private val bill = BillScan.Bill(
        "DMart", null, "INR",
        listOf(BillScan.Item("Milk", 2.0, 6400, "Groceries"), BillScan.Item("Soap", 1.0, 4000, "Household"), BillScan.Item("Bread", 1.0, 4500, "Groceries")),
        taxMinor = 1100, discountMinor = 0, otherChargesMinor = 0, totalMinor = 16000, paymentMethod = "UPI", notes = "",
    )
    private val draft = BillDrafts.from(bill, 7, 1000, 20_000, "{raw}", 3) { name, ai -> if (ai == "Groceries") 1L else if (name == "Soap") 2L else null }

    @Test
    fun `a draft takes the bill, today's date and the picked categories`() {
        assertEquals(20_000L, draft.dateEpochDay)
        assertEquals(listOf(1L, 2L, 1L), draft.items.map { it.categoryId })
        assertTrue(draft.adds)
        assertEquals("{raw}", draft.raw)
    }

    @Test
    fun `entries add up to the total and split with friends`() {
        val entries = BillDrafts.entries(draft.copy(splitWith = listOf("Rahul", "rahul", "Priya")))
        assertEquals(16000L, entries.sumOf { it.amountMinor })
        assertEquals(2, entries.size)
        val groceries = entries.first { it.categoryId == 1L }
        assertEquals(2, groceries.items.size)
        assertEquals(setOf("Rahul", "Priya"), groceries.shares.keys)
        assertEquals(groceries.amountMinor / 3, groceries.shares.getValue("Rahul"))
        assertTrue(groceries.note.startsWith("DMart: Milk ×2"))
    }

    @Test
    fun `items with no category still get logged, and edits show a gap`() {
        val edited = draft.copy(items = draft.items.map { if (it.name == "Soap") it.copy(categoryId = null, amountMinor = 3000) else it })
        assertEquals(1000L, edited.gapMinor)
        assertEquals(1, edited.uncategorised)
        val entries = BillDrafts.entries(edited)
        assertEquals(16000L, entries.sumOf { it.amountMinor })
        assertNotNull(entries.firstOrNull { it.categoryId == null })
    }

    @Test
    fun `drafts survive being saved and read back, and a logged twin is spotted`() {
        val logged = draft.copy(id = 8, loggedIds = listOf(11, 12))
        val back = BillDrafts.decode(BillDrafts.encode(listOf(draft, logged)))
        assertEquals(listOf(draft, logged), back)
        assertEquals(8L, BillDrafts.alreadyLogged(draft, back)?.id)
        assertNull(BillDrafts.alreadyLogged(draft.copy(totalMinor = 1), back))
        assertTrue(BillDrafts.decode("garbage").isEmpty())
    }
}
