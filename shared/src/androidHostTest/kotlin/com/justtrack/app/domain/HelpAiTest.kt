package com.justtrack.app.domain

import com.justtrack.app.data.local.WishlistItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpAiTest {
    @Test
    fun `a new answer takes the old one's place and my note stays`() {
        val first = HelpAi.readWorth("**Verdict:** Wait, it drops often.\nPrice: ₹21,000 on Croma\nWait: Republic Day sale, ₹3,000 less\nInstead: unknown")!!
        assertEquals("", first.instead)
        val once = first.into("For Dad")
        assertTrue(once.startsWith("For Dad\n\n") && "₹21,000" in once)
        val again = HelpAi.Worth("Buy it now").into(once)
        assertTrue(again.startsWith("For Dad") && "Buy it now" in again && "Croma" !in again)
        assertNull(HelpAi.readWorth("Sorry, I couldn't look that up"))
    }

    @Test
    fun `my own notes aren't sent with the question`() {
        val asked = HelpAi.worthPrompt(WishlistItemEntity(title = "Headphones", storeName = "Croma", priceMinor = 2_499_000, createdAtEpochDay = 1, notes = "Secret for Asha"))
        assertTrue("Headphones, from Croma" in asked)
        assertFalse("Asha" in asked)
    }
}
