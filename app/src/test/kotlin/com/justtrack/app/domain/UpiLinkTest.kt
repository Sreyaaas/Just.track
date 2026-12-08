package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiLinkTest {

    @Test
    fun `accepts real looking ids and rejects the rest`() {
        assertTrue(UpiLink.isValidId("ravi.k@okaxis"))
        assertTrue(UpiLink.isValidId(" 9876543210@ybl "))
        assertFalse(UpiLink.isValidId("ravi"))
        assertFalse(UpiLink.isValidId("ravi@"))
        assertFalse(UpiLink.isValidId("@okaxis"))
        assertFalse(UpiLink.isValidId("ravi k@okaxis"))
    }

    @Test
    fun `amount always has two decimals`() {
        assertEquals("1200.00", UpiLink.amountText(120_000))
        assertEquals("1200.50", UpiLink.amountText(120_050))
        assertEquals("0.05", UpiLink.amountText(5))
    }

    @Test
    fun `link carries payee, amount, currency and an encoded note`() {
        val uri = UpiLink.payUri("Ravi.K@OKAXIS", "Ravi Kumar", 120_050, "Himachal trip & food")
        assertEquals(
            "upi://pay?pa=ravi.k@okaxis&pn=Ravi%20Kumar&am=1200.50&cu=INR&tn=Himachal%20trip%20%26%20food",
            uri,
        )
    }

    @Test
    fun `empty name and note are left out`() {
        assertEquals("upi://pay?pa=a1@ybl&am=10.00&cu=INR", UpiLink.payUri("a1@ybl", " ", 1_000, ""))
    }
}
