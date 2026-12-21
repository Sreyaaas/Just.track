package com.justtrack.app.ui.insights

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.SettleUpPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettleSearchTest {
    private fun entry(note: String, minor: Long, category: String? = "Food", id: Long = 1) = TransactionDetailRow(
        id = id, accountId = 1, accountName = "Cash", categoryId = null, categoryName = category, categoryIconKey = null,
        categoryColorHex = null, type = TransactionType.EXPENSE, transferAccountId = null, transferAccountName = null,
        amountMinor = minor, currency = "INR", dateEpochDay = 0, createdAtMillis = 0, description = note,
    )

    private val karmanya = SettleUpPerson("Karmanya", givenMinor = 192_700, receivedMinor = 0, recentEntries = listOf(entry("Book", 45_000, "Shopping")))

    @Test fun `finds by name, what it was for, category and amount`() {
        assertTrue(settleMatches(karmanya, "karm"))
        assertTrue(settleMatches(karmanya, "book"))
        assertTrue(settleMatches(karmanya, "shopping"))
        assertTrue(settleMatches(karmanya, "450"))
        assertTrue(settleMatches(karmanya, "₹1,927"))
        assertTrue(settleMatches(karmanya, "  "))
    }

    @Test fun `leaves out what doesn't fit`() {
        assertFalse(settleMatches(karmanya, "pizza"))
        assertFalse(settleMatches(karmanya, "999"))
    }

    @Test fun `a search for what it was for opens the person on that entry, a name search opens nothing`() {
        val asha = SettleUpPerson("Asha", 50_000, 0, listOf(entry("Open book", 30_000, "Shopping", id = 4), entry("Pizza", 20_000, id = 5)))
        assertEquals(setOf(4L), settleHits(asha, "book"))
        assertEquals(emptySet<Long>(), settleHits(asha, "asha"))
        assertEquals(emptySet<Long>(), settleHits(asha, ""))
    }
}
