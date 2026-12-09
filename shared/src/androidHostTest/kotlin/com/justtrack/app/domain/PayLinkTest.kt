package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayLinkTest {

    @Test
    fun `paypal carries amount and currency`() {
        assertEquals("https://paypal.me/anna/12.50EUR", PayLink.requestUri(PayService.PAYPAL, "anna", 1_250, "eur", "Dinner"))
    }

    @Test
    fun `pasted links and prefixes come down to the handle`() {
        assertEquals("anna", PayLink.cleanHandle(PayService.PAYPAL, "https://www.paypal.me/anna/5"))
        assertEquals("jo", PayLink.cleanHandle(PayService.CASH_APP, "\$jo"))
        assertEquals("sam", PayLink.cleanHandle(PayService.VENMO, "@sam"))
    }

    @Test
    fun `venmo and monzo carry the note`() {
        assertEquals(
            "https://venmo.com/sam?txn=pay&amount=20.00&note=Ski%20trip",
            PayLink.requestUri(PayService.VENMO, "@sam", 2_000, "USD", "Ski trip"),
        )
        assertEquals("https://monzo.me/jo/8.00?d=Pizza", PayLink.requestUri(PayService.MONZO, "jo", 800, "GBP", "Pizza"))
    }

    @Test
    fun `cash app uses the cashtag`() {
        assertEquals("https://cash.app/\$jo/5.00", PayLink.requestUri(PayService.CASH_APP, "jo", 500, "USD", ""))
    }

    @Test
    fun `other link must be https`() {
        assertTrue(PayLink.isValid(PayService.LINK, "https://wise.com/pay/me/annab"))
        assertFalse(PayLink.isValid(PayService.LINK, "http://example.com"))
        assertFalse(PayLink.isValid(PayService.LINK, "wise.com/pay"))
    }

    @Test
    fun `upi only for rupees`() {
        assertTrue(PayLink.supports(PayService.UPI, "INR"))
        assertFalse(PayLink.supports(PayService.UPI, "USD"))
        assertTrue(PayLink.supports(PayService.PAYPAL, "INR"))
    }

    @Test
    fun `default service follows the currency`() {
        assertEquals(PayService.UPI, PayLink.defaultServiceFor("INR"))
        assertEquals(PayService.MONZO, PayLink.defaultServiceFor("GBP"))
        assertEquals(PayService.PAYPAL, PayLink.defaultServiceFor("EUR"))
    }
}
