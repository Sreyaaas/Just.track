package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bus and hostel bookings carry no barcode: everything comes from the words, as a screenshot reads them. */
class TicketNoCodeTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()
    private val today = day(2026, 2, 10)

    private fun show(t: Ticket) = "kind=${t.kind} title=${t.title} from=${t.from}|${t.fromCode} to=${t.to}|${t.toCode} start=${t.startDay}/${t.startMinute} end=${t.endDay}/${t.endMinute} ref=${t.ref}(${t.refLabel}) seat=${t.seat} class=${t.travelClass} pax=${t.passengers} amt=${t.amountMinor}"

    @Test
    fun `a bus app screenshot, label above value`() {
        val text = """
            redBus
            Bangalore → Hyderabad
            Sat, 14 Mar 2026
            SRS Travels
            A/C Sleeper (2+1)
            Boarding point
            Madiwala
            21:30
            Dropping point
            Ameerpet
            06:15
            Ticket No
            TS4F7A2B91
            Seat No(s)
            L4
            Total Fare
            ₹ 920
        """.trimIndent()
        assertTrue(Tickets.looksLikeTicket(text))
        val t = TicketReader.read(text, emptyList(), 1L, 1L, today).ticket
        println(show(t))
        assertEquals(TicketKind.BUS, t.kind)
        assertEquals("SRS Travels", t.title)
        assertEquals("Madiwala" to "Ameerpet", t.from to t.to)
        assertEquals(day(2026, 3, 14) to 21 * 60 + 30, t.startDay to t.startMinute)
        assertEquals(day(2026, 3, 15) to 6 * 60 + 15, t.endDay to t.endMinute)
        assertEquals("A/C Sleeper (2+1)", t.travelClass)
        assertEquals("TS4F7A2B91", t.ref)
        assertEquals("L4", t.seat)
        assertEquals(92000L, t.amountMinor)
    }

    @Test
    fun `a hostel app screenshot`() {
        val text = """
            zostel
            Zostel Goa (Anjuna)
            Booking ID
            ZST29384756
            Check-in
            Fri, 20 Mar 2026
            12:00 PM
            Check-out
            Mon, 23 Mar 2026
            10:00 AM
            Guest Name
            Asha Rao
            Room
            6 Bed Mixed Dorm
            Total Amount
            ₹ 3,450
        """.trimIndent()
        assertTrue(Tickets.looksLikeTicket(text))
        val t = TicketReader.read(text, emptyList(), 1L, 1L, today).ticket
        println(show(t))
        assertEquals(TicketKind.STAY, t.kind)
        assertEquals("ZST29384756", t.ref)
        assertEquals(day(2026, 3, 20) to 12 * 60, t.startDay to t.startMinute)
        assertEquals(day(2026, 3, 23) to 10 * 60, t.endDay to t.endMinute)
        assertEquals("6 Bed Mixed Dorm", t.seat)
        assertEquals(345000L, t.amountMinor)
        assertTrue(t.title, t.title.contains("Zostel"))
    }

    @Test
    fun `a hostel booking mail`() {
        val text = """
            Hostelworld booking confirmed
            Booking reference: 123-456789
            Property: Madpackers Delhi
            Arriving: 20 Mar 2026
            Departing: 23 Mar 2026
            Guest Name: Asha Rao
            Total: INR 2,400
        """.trimIndent()
        assertTrue(Tickets.looksLikeTicket(text))
        val t = TicketReader.read(text, emptyList(), 1L, 1L, today).ticket
        println(show(t))
        assertEquals(TicketKind.STAY, t.kind)
        assertEquals("Madpackers Delhi", t.title)
        assertEquals("123-456789", t.ref)
        assertEquals(day(2026, 3, 20), t.startDay)
        assertEquals(day(2026, 3, 23), t.endDay)
    }
}
