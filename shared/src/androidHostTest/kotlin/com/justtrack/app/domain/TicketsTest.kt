package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketsTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()

    @Test
    fun `an IRCTC mail`() {
        val text = """
            Booking Confirmation on IRCTC, Train: 12627, 15-Jan-2027, SL, SBC - NDLS
            PNR No. : 4521837690
            Train No./Name : 12627/KARNATAKA EXP
            From : KSR BENGALURU (SBC)   To : NEW DELHI (NDLS)
            Date of Journey : 15-Jan-2027   Departure* : 19:20   Arrival* : 17-Jan-2027 09:00
            Class : SLEEPER CLASS (SL)   Quota : GENERAL
            Passenger 1 : RAVI KUMAR   Booking Status : CNF/S5/32/LOWER
            Total Fare : ₹ 1,245.50
        """.trimIndent()
        assertTrue(Tickets.looksLikeTicket(text))
        val t = Tickets.read(text, 1, 0)
        assertEquals(TicketKind.TRAIN, t.kind)
        assertEquals("4521837690", t.ref)
        assertEquals("PNR", t.refLabel)
        assertEquals("SBC", t.fromCode); assertEquals("NDLS", t.toCode)
        assertEquals(day(2027, 1, 15), t.startDay)
        assertEquals(19 * 60 + 20, t.startMinute)
        assertEquals(day(2027, 1, 17), t.endDay)
        assertEquals(9 * 60, t.endMinute)
        assertTrue(t.title.contains("KARNATAKA"))
        assertTrue(t.seat.contains("S5"))
        assertEquals("SLEEPER CLASS (SL)", t.travelClass)
        assertEquals(124550L, t.amountMinor)
    }

    @Test
    fun `an IndiGo booking`() {
        val text = """
            Your IndiGo booking is confirmed. PNR: X7K2QA
            Flight 6E 2134  BLR → DEL
            Departure: Fri, 12 Feb 2027 06:15 Terminal 1   Arrival: 09:05
            Passenger: Asha Rao   Seat: 14C
            Grand Total: INR 6,480
        """.trimIndent()
        assertTrue(Tickets.looksLikeTicket(text))
        val t = Tickets.read(text, 2, 0)
        assertEquals(TicketKind.FLIGHT, t.kind)
        assertEquals("X7K2QA", t.ref)
        assertEquals("BLR", t.fromCode); assertEquals("DEL", t.toCode)
        assertEquals(day(2027, 2, 12), t.startDay)
        assertEquals(6 * 60 + 15, t.startMinute)
        assertEquals("IndiGo 6E 2134", t.title)
        assertEquals("14C", t.seat)
        assertEquals("", t.to)
        assertEquals(648000L, t.amountMinor)
    }

    @Test
    fun `a hotel stay with check-in and check-out`() {
        val text = """
            Booking.com confirmation. Booking ID: 4410982231
            Hotel: The Hosteller Manali
            Check-in: 20 March 2027 from 12:00 PM
            Check-out: 23 March 2027 until 11:00 AM
            Room Type: 6 Bed Mixed Dorm   Total Price: Rs. 3,150
        """.trimIndent()
        val t = Tickets.read(text, 3, 0)
        assertEquals(TicketKind.STAY, t.kind)
        assertEquals("4410982231", t.ref)
        assertEquals(day(2027, 3, 20), t.startDay); assertEquals(12 * 60, t.startMinute)
        assertEquals(day(2027, 3, 23), t.endDay); assertEquals(11 * 60, t.endMinute)
        assertTrue(t.title.startsWith("The Hosteller"))
    }

    @Test
    fun `a bus ticket and a show`() {
        val bus = Tickets.read(
            "redBus Ticket No: TS8812345 Operator: VRL Travels\nBoarding Point: Majestic (Bengaluru)\nDate of Journey: 05/04/2027 21:30\nSeat No: L4, L5\nTotal Fare: ₹ 1,800",
            4, 0,
        )
        assertEquals(TicketKind.BUS, bus.kind)
        assertEquals("TS8812345", bus.ref)
        assertEquals(day(2027, 4, 5), bus.startDay)
        assertEquals(21 * 60 + 30, bus.startMinute)
        assertEquals("L4, L5", bus.seat)
        val show = Tickets.read("BookMyShow Booking ID: WK9Q3TZ\nMovie: Dune Part Three\nShowtime: Sat, 10 Apr 2027 07:45 PM\nScreen 4, Seats: J11, J12", 5, 0)
        assertEquals(TicketKind.EVENT, show.kind)
        assertEquals(19 * 60 + 45, show.startMinute)
        assertEquals("Dune Part Three", show.title)
    }

    @Test
    fun `ordinary messages aren't tickets, and the AI answer reads`() {
        assertFalse(Tickets.looksLikeTicket("Hey, are we still on for dinner at 8? Booked a table."))
        val t = Tickets.fromAi("""```json
            {"kind":"flight","title":"Akasa QP 1104","from":"Mumbai","from_code":"bom","to":"Goa","to_code":"GOX","start":"2027-05-01 10:40","end":"2027-05-01 11:55","ref":"ab12cd","seat":"3A","passengers":["Sam"],"amount":"4,210.50"}
            ```""", 6, 0)!!
        assertEquals(TicketKind.FLIGHT, t.kind)
        assertEquals("BOM", t.fromCode)
        assertEquals(day(2027, 5, 1), t.startDay)
        assertEquals(10 * 60 + 40, t.startMinute)
        assertEquals("AB12CD", t.ref)
        assertEquals(421050L, t.amountMinor)
    }

    @Test
    fun `upcoming soonest first, past latest first, duplicates found`() {
        val a = Ticket(1, TicketKind.TRAIN, startDay = 100, ref = "P1")
        val b = Ticket(2, TicketKind.FLIGHT, startDay = 90)
        val c = Ticket(3, TicketKind.STAY, startDay = 50, endDay = 60)
        val d = Ticket(4, TicketKind.EVENT, startDay = 40)
        val (up, past) = Tickets.sorted(listOf(a, b, c, d), today = 80)
        assertEquals(listOf(2L, 1L), up.map { it.id })
        assertEquals(listOf(3L, 4L), past.map { it.id })
        assertEquals(1L, Tickets.duplicateOf(a.copy(id = 9, ref = "p1"), listOf(a, b))?.id)
        assertEquals("07:05", Tickets.time(425))
    }
}
