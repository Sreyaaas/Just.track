package com.justtrack.app.domain

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class PackingTest {
    @Test
    fun `a flight and a stay get airport and check-in things, with clothes for the days`() {
        val list = Packing.starter(setOf(TicketKind.FLIGHT, TicketKind.STAY), nights = 4)
        assertTrue("Clothes for 5 days" in list)
        assertTrue("Web check-in done" in list)
        assertTrue("Booking ID for check-in" in list)
        assertFalse("Neck pillow" in list)
        assertEquals(list.size, list.distinct().size)
    }

    @Test
    fun `a day trip by bus with no dates still makes sense`() {
        val noDates = Packing.starter(setOf(TicketKind.BUS), nights = null)
        assertTrue("Clothes" in noDates && "Neck pillow" in noDates)
        val dayTrip = Packing.starter(emptySet(), nights = 0)
        assertTrue("A change of clothes" in dayTrip)
        assertFalse("Laundry bag" in dayTrip)
        assertFalse("Web check-in done" in dayTrip)
    }
}
