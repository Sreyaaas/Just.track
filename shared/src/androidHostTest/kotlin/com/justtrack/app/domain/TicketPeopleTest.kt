package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Everyone on a booking with their own seat, where a stay is, and the odd ways tickets print things. */
class TicketPeopleTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()
    private val today = day(2026, 2, 10)
    private fun read(text: String) = TicketReader.read(text, emptyList(), 1L, 1L, today)

    @Test
    fun `a bus for four, names and seats in a table`() {
        val r = read("""
            redBus
            Ticket No: TS4F7A2B91
            Operator: SRS Travels
            From: Bangalore   To: Goa
            Departure: 14 Mar 2026, 21:30
            Passenger Name   Age   Gender   Seat
            Asha Rao   28   F   L4
            Ravi Kumar   30   M   L5
            Meena Iyer   27   F   U1
            Arjun Shah   31   M   U2
            Total Fare: ₹ 3,680
        """.trimIndent())
        val p = r.ticket.people
        assertEquals(listOf("Asha Rao", "Ravi Kumar", "Meena Iyer", "Arjun Shah"), p.map { it.name })
        assertEquals(listOf("L4", "L5", "U1", "U2"), p.map { it.seat })
        assertEquals("L4, L5, U1, U2", r.ticket.seat)
        assertTrue(TicketField.PASSENGERS in r.sure)
        assertTrue(TicketReader.problems(r.ticket, today).isEmpty())
    }

    @Test
    fun `four seats and no names`() {
        val t = read("""
            Your bus ticket is confirmed
            Ticket No: ZB88123
            zingbus  Bangalore to Goa
            Departure: 14 Mar 2026, 21:30
            Seat No(s): L4, L5, U1, U2
            4 Passengers
        """.trimIndent()).ticket
        assertEquals(4, t.people.size)
        assertEquals(listOf("L4", "L5", "U1", "U2"), t.people.map { it.seat })
    }

    @Test
    fun `names in one line and seats in another`() {
        val t = read("""
            IntrCity SmartBus
            Booking ID: IC7781234
            Passengers: Asha Rao, Ravi Kumar
            Seats: 12, 13
            Departure: 14 Mar 2026 22:00
        """.trimIndent()).ticket
        assertEquals(listOf(Traveller("Asha Rao", "12"), Traveller("Ravi Kumar", "13")), t.people)
    }

    @Test
    fun `IRCTC passengers, one waitlisted`() {
        val r = read("""
            IRCTC
            PNR No.: 4512345678
            Train No./Name: 12627/KARNATAKA EXP
            Date of Journey: 05-Mar-2026
            Passenger Details
            #  Name  Age  Gender  Booking Status  Current Status
            1. ASHA RAO  28  F  CNF/S5/41/LOWER  CNF/S5/41/LOWER
            2. RAVI KUMAR  30  M  WL/12  WL/8
        """.trimIndent())
        val p = r.ticket.people
        assertEquals(2, p.size)
        assertEquals(Traveller("Asha Rao", "S5 · 41 · Lower", "28 F · Confirmed"), p[0])
        assertEquals("Ravi Kumar", p[1].name)
        assertEquals("", p[1].seat)
        assertTrue(p[1].detail, p[1].detail.contains("Waitlist 8"))
    }

    @Test
    fun `a hotel's address under its name, phone and guests`() {
        val t = read("""
            Booking confirmed
            The Lazy Lagoon Resort
            Plot 14, Vagator Beach Road,
            Anjuna, Goa 403509
            Call the property: +91 98230 12345
            Booking ID: LL20394
            Check-in: 20 Mar 2026, 14:00
            Check-out: 23 Mar 2026, 11:00
            2 Adults, 1 Child · 1 Room
            Pay at hotel
        """.trimIndent()).ticket
        assertEquals(TicketKind.STAY, t.kind)
        assertEquals("The Lazy Lagoon Resort", t.title)
        assertEquals("Plot 14, Vagator Beach Road, Anjuna, Goa 403509", t.address)
        assertEquals("+91 98230 12345", t.phone)
        assertEquals(3, t.people.size)
        assertEquals(1, t.rooms)
        assertTrue(t.note.contains("Pay at"))
        assertEquals("", t.seat)
    }

    @Test
    fun `a labelled address and a show's venue`() {
        val stay = read("""
            Booking.com
            Confirmation Number: 4021938475
            Property: Madpackers Delhi
            Address: 2 Hauz Khas Village, New Delhi 110016
            Check-in: 20 Mar 2026
            Check-out: 22 Mar 2026
        """.trimIndent()).ticket
        assertEquals("2 Hauz Khas Village, New Delhi 110016", stay.address)
        val show = read("""
            BookMyShow
            Booking ID: WZ8K4Q2
            Movie: Dune Part Three
            Venue: PVR Orion Mall, Rajajinagar
            Show Time: 15 Mar 2026, 18:30
            Seats: J7, J8, J9
            Tickets: 3
        """.trimIndent()).ticket
        assertEquals("PVR Orion Mall, Rajajinagar", show.place)
        assertEquals(listOf("J7", "J8", "J9"), show.people.map { it.seat })
    }

    @Test
    fun `days printed without a year`() {
        val t = read("""
            zostel
            Zostel Goa (Anjuna)
            Booking ID: ZST29384756
            Check-in: Fri, 20 Mar
            Check-out: Mon, 23 Mar
        """.trimIndent()).ticket
        assertEquals(day(2026, 3, 20), t.startDay)
        assertEquals(day(2026, 3, 23), t.endDay)
    }

    @Test
    fun `an overnight bus with the day only once`() {
        val t = read("""
            redBus
            Ticket No: TS99887766
            Sat, 14 Mar
            Boarding point
            Madiwala
            21:30
            Dropping point
            Panaji
            07:45
        """.trimIndent()).ticket
        assertEquals(day(2026, 3, 14) to 21 * 60 + 30, t.startDay to t.startMinute)
        assertEquals(day(2026, 3, 15) to 7 * 60 + 45, t.endDay to t.endMinute)
    }

    @Test
    fun `mistakes about people are caught`() {
        val t = Ticket(1, TicketKind.BUS, "SRS", startDay = today + 3, ref = "TS1234",
            travellers = listOf(Traveller("A", "L4"), Traveller("B", "L4"), Traveller("C", "")))
        val p = TicketReader.problems(t, today)
        assertTrue(p.toString(), TicketField.PASSENGERS in p)
        assertTrue(p.toString(), TicketField.SEAT in p)
    }

    @Test
    fun `old tickets still show their people`() {
        val old = Ticket(1, TicketKind.BUS, passengers = listOf("Asha", "Ravi"), seat = "L4, L5")
        assertEquals(listOf(Traveller("Asha", "L4"), Traveller("Ravi", "L5")), old.people)
        val stay = Ticket(2, TicketKind.STAY, from = "Anjuna, Goa")
        assertEquals("Anjuna, Goa", stay.place)
    }

    @Test
    fun `an AI's answer fills every part`() {
        val t = Tickets.fromAi("""{"kind":"bus","title":"SRS Travels","start":"2026-03-14 21:30","ref":"TS1",
            "travellers":[{"name":"Asha Rao","seat":"L4","detail":"28 F"},{"name":"","seat":"L5"}],
            "address":"Madiwala, Bengaluru 560068","phone":"+91 98450 11111","rooms":0,"amount":1840}""", 5, 5)!!
        assertEquals(2, t.people.size)
        assertEquals("L4, L5", t.seat)
        assertEquals("Madiwala, Bengaluru 560068", t.address)
        assertEquals("+91 98450 11111", t.phone)
    }
}
