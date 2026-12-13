package com.justtrack.app.ui.sections

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitPriceTest {
    @Test
    fun pricesAfterTheWords() {
        assertEquals("Shoes" to 250000L, splitPrice("Shoes 2500"))
        assertEquals("Jacket" to 399900L, splitPrice("Jacket ₹3,999"))
        assertEquals("mx master" to 900000L, splitPrice("mx master 9k"))
        assertEquals("Socks" to 9900L, splitPrice("Socks rs 99"))
        assertEquals("Gloves" to 45000L, splitPrice("Gloves - 450"))
    }

    @Test
    fun numbersThatArentPrices() {
        assertEquals("2 towels" to null, splitPrice("2 towels"))
        assertEquals("iphone 15" to null, splitPrice("iphone 15"))
        assertEquals("ps5" to null, splitPrice("ps5"))
        assertEquals("Clean room" to null, splitPrice("Clean room"))
        assertEquals("2024" to null, splitPrice("2024"))
    }
}
