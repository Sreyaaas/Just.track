package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayMessagesTest {
    private val line = "Scan the QR or pay to asha@okaxis"

    private fun all(note: String) = PayMessages.Tone.entries.flatMap { tone ->
        (0 until PayMessages.count(tone)).map { PayMessages.message(tone, it, "Ravi", "₹1,240", note, line) }
    }

    @Test
    fun `every message says how much, what for and how to pay`() {
        all("Dinner").forEach {
            assertTrue(it, "₹1,240 for Dinner" in it)
            assertTrue(it, it.endsWith(line))
        }
        assertEquals(all("Dinner").size, all("Dinner").toSet().size)
    }

    @Test
    fun `no note leaves no gap`() = all("  ").forEach {
        assertFalse(it, " for  " in it || " for ." in it || "  " in it)
    }

    @Test
    fun `shuffling past the end starts again`() {
        val count = PayMessages.count(PayMessages.Tone.FUNNY)
        fun at(i: Int) = PayMessages.message(PayMessages.Tone.FUNNY, i, "Ravi", "₹10", "", line)
        assertEquals(at(0), at(count))
        assertEquals(at(count - 1), at(-1))
    }
}
