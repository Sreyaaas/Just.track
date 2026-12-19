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

class MulDivTest {
    @org.junit.Test
    fun `exact for money and safe for huge numbers`() {
        org.junit.Assert.assertEquals(20_000L, MulDiv.of(30_000, 60_000, 90_000))
        org.junit.Assert.assertEquals(33L, MulDiv.of(100, 1, 3))
        org.junit.Assert.assertEquals(0L, MulDiv.of(5, 7, 0))
        org.junit.Assert.assertEquals(5_000_000_000_000L, MulDiv.of(10_000_000_000_000L, 5_000_000_000L, 10_000_000_000L))
        org.junit.Assert.assertEquals(Long.MAX_VALUE / 2, MulDiv.of(Long.MAX_VALUE, 1L, 2L))
    }
}
