package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordMatchTest {
    @Test
    fun `fixed costs match whole words only`() {
        listOf("Rent", "House rent", "PG", "Car EMI", "EMIs", "Health insurance", "Room deposit", "Hostel fee", "house_rent")
            .forEach { assertTrue(it, SpendAnalysisHelper.isFixedCategoryName(it)) }
        listOf("Gemini Pro", "Chemist", "Sent to parents", "RPG upgrade", "Software release", "Current bill", "Parenting")
            .forEach { assertFalse(it, SpendAnalysisHelper.isFixedCategoryName(it)) }
    }

    @Test
    fun `quick notes split on a comma with or without a space`() {
        assertEquals(listOf(QuickNote.Item("chai", 2000), QuickNote.Item("auto", 6000)), QuickNote.parse("chai 20,auto 60"))
        assertEquals(listOf(QuickNote.Item("chai", 2000), QuickNote.Item("auto", 6000)), QuickNote.parse("chai 20, auto 60"))
        assertEquals(listOf(QuickNote.Item("rent", 1_000_000)), QuickNote.parse("rent 10,000"))
        assertEquals(listOf(QuickNote.Item("laptop", 1_00_000_00)), QuickNote.parse("laptop 1,00,000"))
        assertEquals(listOf(QuickNote.Item("chai", 2000), QuickNote.Item("auto", 6000)), QuickNote.parse("chai 20,₹60 auto"))
    }
}
