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
    fun `one entry per item, each with its share of the tax, adding up to the total`() {
        val entries = BillDrafts.entries(draft)
        assertEquals(3, entries.size)
        assertEquals(16000L, entries.sumOf { it.amountMinor })
        assertEquals("Milk ×2 · DMart", entries[0].note)
        assertTrue(entries[0].amountMinor > 6400L)
    }

    @Test
    fun `per category when asked, and splits follow who it's for`() {
        val d = draft.copy(perItem = false, splitWith = listOf("Rahul", "rahul", "Priya"))
        val entries = BillDrafts.entries(d)
        assertEquals(2, entries.size)
        assertEquals(16000L, entries.sumOf { it.amountMinor })
        val groceries = entries.first { it.categoryId == 1L }
        assertEquals(setOf("Rahul", "Priya"), groceries.shares.keys)
        val mine = BillDrafts.entries(draft.copy(splitWith = listOf("Priya"), items = draft.items.map { if (it.name == "Soap") it.copy(forWhom = "Rahul") else if (it.name == "Milk") it.copy(forWhom = DraftItem.ME) else it }))
        assertEquals(mapOf("Rahul" to mine.first { it.items.single().name == "Soap" }.amountMinor), mine.first { it.items.single().name == "Soap" }.shares)
        assertTrue(mine.first { it.items.single().name == "Milk" }.shares.isEmpty())
        assertEquals(setOf("Priya"), mine.first { it.items.single().name == "Bread" }.shares.keys)
    }

    @Test
    fun `a skipped item takes its share out, and deleted entries send the bill back`() {
        val skipped = BillDrafts.entries(draft.copy(items = draft.items.map { if (it.name == "Soap") it.copy(skipped = true) else it }))
        assertEquals(2, skipped.size)
        assertEquals(16000L - BillDrafts.spread(draft)[1], skipped.sumOf { it.amountMinor })
        val logged = draft.copy(loggedIds = listOf(5, 6, 7), loggedAtMillis = 9)
        assertEquals(listOf(5L, 7L), BillDrafts.follow(logged, setOf(5, 7, 99)).loggedIds)
        val back = BillDrafts.follow(logged, emptySet())
        assertTrue(!back.isLogged)
        assertNull(back.loggedAtMillis)
        assertTrue(BillDrafts.follow(logged, setOf(5, 6, 7)) === logged)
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

    @Test
    fun `a coupon line comes off the items instead of being dropped`() {
        // ₹100 of food, a ₹20 coupon line, ₹80 paid.
        val d = draft.copy(totalMinor = 8000, items = listOf(
            draft.items[0].copy(amountMinor = 6000), draft.items[1].copy(amountMinor = 4000),
            draft.items[2].copy(name = "Coupon", amountMinor = -2000),
        ))
        val entries = BillDrafts.entries(d)
        assertEquals(8000L, entries.sumOf { it.amountMinor })
        assertEquals(listOf(4800L, 3200L, 0L), BillDrafts.spread(d))
    }

    @Test
    fun `per category keeps yours apart from what's shared`() {
        val d = draft.copy(perItem = false, splitWith = listOf("Rahul"), items = draft.items.mapIndexed { i, it -> if (i == 0) it.copy(forWhom = DraftItem.ME) else it })
        val groceries = BillDrafts.entries(d).filter { it.categoryId == 1L }
        assertEquals(2, groceries.size)
        assertTrue(groceries.single { it.items.single().name == "Milk" }.shares.isEmpty())
        assertTrue(groceries.single { it.items.single().name == "Bread" }.shares.containsKey("Rahul"))
    }
}
