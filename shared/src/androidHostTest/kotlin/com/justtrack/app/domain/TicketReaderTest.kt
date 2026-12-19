package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Made-up tickets laid out the way these sites and boarding passes lay theirs out. */
class TicketReaderTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()
    private val today = day(2026, 2, 10)

    private fun pass(name: String, pnr: String, from: String, to: String, carrier: String, flight: String, doy: String, cabin: Char, seat: String, extra: String = "") =
        "M1" + name.padEnd(20) + "E" + pnr.padEnd(7) + from + to + carrier.padEnd(3) + flight.padEnd(5) + doy + cabin + seat + "0001 " + "1" + "00" + extra

    @Test
    fun `a boarding pass barcode is read exactly`() {
        val t = TicketReader.boardingPass(pass("SHARMA/RAHUL MR", "ABC123", "BLR", "DEL", "6E", "2134", "045", 'Y', "012A"), today)!!
        assertEquals(TicketKind.FLIGHT, t.kind)
        assertEquals("IndiGo 6E 2134", t.title)
        assertEquals("BLR" to "DEL", t.fromCode to t.toCode)
        assertEquals("Bengaluru" to "Delhi", t.from to t.to)
        assertEquals(day(2026, 2, 14), t.startDay)
        assertEquals("ABC123", t.ref)
        assertEquals("12A", t.seat)
        assertEquals("Economy", t.travelClass)
        assertEquals(listOf("Rahul Sharma"), t.passengers)
    }

    @Test
    fun `a boarding pass near new year takes the nearest year`() {
        val t = TicketReader.boardingPass(pass("RAO/ASHA MS", "XYZ987", "BOM", "DXB", "EK", "0501", "003", 'J', "007K"), day(2026, 12, 29))!!
        assertEquals(day(2027, 1, 3), t.startDay)
        assertEquals("Emirates EK 501", t.title)
        assertEquals("Business", t.travelClass)
        assertEquals("7K", t.seat)
    }

    @Test
    fun `other codes are not boarding passes`() {
        assertNull(TicketReader.boardingPass("https://example.com/t/123", today))
        assertNull(TicketReader.boardingPass("M1" + "x".repeat(70), today))
    }

    @Test
    fun `an IRCTC QR code with labelled lines`() {
        val qr = "PNR No.:4512345678,\nTXN ID:100004567890123,\nPassenger Name:RAHUL KUMAR,\nGender:Male,\nAge:28,\nStatus:CNF/S5/41/MIDDLE," +
            "\nQuota:GENERAL (GN),\nTrain No.:12627,\nTrain Name:KARNATAKA EXP,\nScheduled Departure:05-Mar-2026 19:20,\nDate Of Journey:05-Mar-2026," +
            "\nBoarding At:SBC,\nClass:SLEEPER CLASS (SL),\nFrom:KSR BENGALURU (SBC),\nTo:NEW DELHI (NDLS),\nTicket Fare: Rs 850.0"
        val r = TicketReader.fromCode(qr, today)!!
        val t = r.ticket
        assertEquals(TicketKind.TRAIN, t.kind)
        assertEquals("4512345678", t.ref)
        assertEquals("12627 Karnataka Exp", t.title)
        assertEquals("SBC" to "NDLS", t.fromCode to t.toCode)
        assertEquals("KSR Bengaluru" to "New Delhi", t.from to t.to)
        assertEquals(day(2026, 3, 5), t.startDay)
        assertEquals(19 * 60 + 20, t.startMinute)
        assertEquals("S5 · 41 · Middle", t.seat)
        assertEquals(listOf("Rahul Kumar"), t.passengers)
        assertEquals(85_000L, t.amountMinor)
        assertTrue(TicketField.REF in r.sure && TicketField.START in r.sure)
    }

    @Test
    fun `an IRCTC e-ticket, labels and values on their own lines`() {
        val text = """
            IRCTC  Electronic Reservation Slip
            PNR
            4512345678
            Train No./Name
            12627/KARNATAKA EXP
            Class
            SLEEPER CLASS (SL)
            Booked From
            KSR BENGALURU (SBC)
            Boarding At
            YESVANTPUR JN (YPR)
            To
            NEW DELHI (NDLS)
            Departure*
            19:45 05-Mar-2026
            Arrival*
            06:10 07-Mar-2026
            Total Fare
            ₹ 1,250.00
        """.trimIndent()
        val r = TicketReader.read(text, emptyList(), 1L, 1L, today)
        val t = r.ticket
        assertEquals(TicketKind.TRAIN, t.kind)
        assertEquals("12627 Karnataka Exp", t.title)
        assertEquals("YPR", t.fromCode) // where you get on, not where it was booked from
        assertEquals("NDLS", t.toCode)
        assertEquals(day(2026, 3, 5) to 19 * 60 + 45, t.startDay to t.startMinute)
        assertEquals(day(2026, 3, 7) to 6 * 60 + 10, t.endDay to t.endMinute)
        assertEquals(125_000L, t.amountMinor)
        assertTrue("came from IRCTC: ${r.source}", r.source.contains("IRCTC"))
        assertTrue(TicketReader.problems(t, today).isEmpty())
    }

    @Test
    fun `a redBus mail`() {
        val text = """
            Your redBus ticket is confirmed
            Ticket No: TS4F7A2B91
            Operator: SRS Travels
            From: Bangalore   To: Hyderabad
            Boarding Point: Madiwala - Opp. Bus Stand
            Departure: 12 Mar 2026, 21:30
            Seat No: L4, L5
            Passenger Name: Asha Rao
            Total Fare: Rs. 1,840
        """.trimIndent()
        val t = TicketReader.read(text, emptyList(), 1L, 1L, today).ticket
        assertEquals(TicketKind.BUS, t.kind)
        assertEquals("TS4F7A2B91", t.ref)
        assertEquals("Ticket no.", t.refLabel)
        assertEquals("SRS Travels", t.title)
        assertEquals("Madiwala - Opp. Bus Stand", t.from)
        assertEquals("Hyderabad", t.to)
        assertEquals(day(2026, 3, 12) to 21 * 60 + 30, t.startDay to t.startMinute)
        assertEquals("L4, L5", t.seat)
    }

    @Test
    fun `a BookMyShow mail`() {
        val text = """
            BookMyShow
            Booking ID: WZ8K4Q2
            Movie: Dune Part Three (UA) - English
            Venue: PVR Forum Mall, Koramangala
            Show Time: Sat, 14 Mar 2026 | 07:15 PM
            Screen: AUDI 3
            Seats: J12, J13
            Total Amount: Rs. 720.00
        """.trimIndent()
        val t = TicketReader.read(text, emptyList(), 1L, 1L, today).ticket
        assertEquals(TicketKind.EVENT, t.kind)
        assertEquals("WZ8K4Q2", t.ref)
        assertEquals("Dune Part Three (UA) - English", t.title)
        assertEquals("PVR Forum Mall, Koramangala", t.place)
        assertEquals(day(2026, 3, 14) to 19 * 60 + 15, t.startDay to t.startMinute)
        assertEquals("J12, J13", t.seat)
        assertTrue(t.note.contains("Screen"))
    }

    @Test
    fun `the barcode wins over the words`() {
        val words = "IndiGo booking. PNR: ZZZ999. Flight 6E 999 from Chennai to Kolkata on 20 Feb 2026 at 10:05"
        val code = pass("SHARMA/RAHUL MR", "ABC123", "BLR", "DEL", "6E", "2134", "045", 'Y', "012A")
        val r = TicketReader.read(words, listOf(code to "PDF_417"), 1L, 1L, today)
        assertEquals("ABC123", r.ticket.ref)
        assertEquals("BLR", r.ticket.fromCode)
        assertEquals(code, r.ticket.code)
        assertEquals("PDF_417", r.ticket.codeFormat)
        assertTrue(r.source.contains("boarding"))
        assertFalse(TicketField.REF in r.guessed)
    }

    @Test
    fun `mistakes are caught`() {
        val ok = Ticket(1, TicketKind.TRAIN, ref = "4512345678", refLabel = "PNR", fromCode = "SBC", toCode = "NDLS", startDay = today + 5)
        assertTrue(TicketReader.problems(ok, today).isEmpty())
        assertNotNull(TicketReader.problems(ok.copy(ref = "45123"), today)[TicketField.REF])
        assertNotNull(TicketReader.problems(ok.copy(startDay = null), today)[TicketField.START])
        assertNotNull(TicketReader.problems(ok.copy(endDay = today + 4), today)[TicketField.END])
        assertNotNull(TicketReader.problems(ok.copy(toCode = "SBC"), today)[TicketField.TO])
        assertNotNull(TicketReader.problems(ok.copy(startDay = today - 900), today)[TicketField.START])
        val flight = Ticket(2, TicketKind.FLIGHT, ref = "ABC123", refLabel = "PNR", fromCode = "BLRX", toCode = "DEL", startDay = today)
        assertNotNull(TicketReader.problems(flight, today)[TicketField.FROM])
    }

    @Test
    fun `dates written with dots are not read as times`() {
        val t = TicketReader.labelled("Train No: 12627\nDeparture: 05.03.2026\nPNR: 4512345678").ticket
        assertEquals(day(2026, 3, 5), t.startDay)
        assertNull(t.startMinute)
    }
}

class TicketGuessTest {
    @org.junit.Test
    fun `a place in a sentence stops at the next part`() {
        val t = Tickets.read("Train 12627 from Bangalore to Delhi on 05 Mar 2027, PNR 4512345678", 1, 1)
        org.junit.Assert.assertEquals("Bangalore", t.from)
        org.junit.Assert.assertEquals("Delhi", t.to)
        org.junit.Assert.assertEquals("Delhi", Tickets.read("Train 12627 from Bangalore to Delhi PNR 4512345678", 1, 1).to)
    }
}
