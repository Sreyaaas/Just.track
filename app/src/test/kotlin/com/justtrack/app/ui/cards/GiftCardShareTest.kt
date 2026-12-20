package com.justtrack.app.ui.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GiftCardShareTest {
    private val today = LocalDate.of(2026, 12, 20).toEpochDay()

    @Test
    fun `parses flipkart 16-digit card number and 6-digit PIN`() {
        val text = """
            Your Flipkart E-Gift Voucher is ready!
            Card Number: 6000 1234 5678 9012
            PIN: 482910
            Amount: Rs. 1,500
            Valid till: 31 Dec 2027
        """.trimIndent()
        val parsed = parseGiftCardText(text, today)
        assertEquals("Flipkart gift card", parsed.name)
        assertEquals("6000 1234 5678 9012", parsed.codeOrNumber)
        assertEquals("482910", parsed.pin)
        assertEquals(150_000L, parsed.amountMinor)
        assertEquals(LocalDate.of(2027, 12, 31).toEpochDay(), parsed.expiryEpochDay)
        assertTrue(looksLikeGiftCard(text))
    }

    @Test
    fun `parses amazon pay claim code without PIN`() {
        val text = """
            You received an Amazon Pay Gift Card worth ₹500
            Claim Code: AQ12-BC34DE-56FG
            Expires on 15 Jan 2028
        """.trimIndent()
        val parsed = parseGiftCardText(text, today)
        assertEquals("Amazon Pay gift card", parsed.name)
        assertEquals("AQ12-BC34DE-56FG", parsed.codeOrNumber)
        assertEquals("", parsed.pin)
        assertEquals(50_000L, parsed.amountMinor)
        assertEquals(LocalDate.of(2028, 1, 15).toEpochDay(), parsed.expiryEpochDay)
    }

    @Test
    fun `round trips GiftCardDetails cleanly`() {
        val original = GiftCardDetails(
            codeOrNumber = "6000 1234 5678 9012",
            pin = "482910",
            note = "Birthday voucher",
        )
        val decoded = GiftCardDetails.parse(original.formatForStorage())
        assertEquals(original, decoded)
    }

    @Test
    fun `parses legacy single-line format and non-gift text`() {
        val legacy = GiftCardDetails.parse("Code: MYNTRA-1234 · PIN: 9012")
        assertEquals("MYNTRA-1234", legacy.codeOrNumber)
        assertEquals("9012", legacy.pin)
        assertFalse(looksLikeGiftCard("Hey let's meet for chai at 5pm"))
    }
}
