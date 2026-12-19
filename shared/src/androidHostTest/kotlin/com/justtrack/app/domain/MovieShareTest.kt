package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cinema bookings shared from BookMyShow, District and PVR come in whole. */
class MovieShareTest {
    private val today = kotlinx.datetime.LocalDate(2026, 12, 20).toEpochDays().toLong()
    private fun day(m: Int, d: Int) = kotlinx.datetime.LocalDate(2026, m, d).toEpochDays().toLong()
    private fun read(text: String) = TicketReader.readAll(text, emptyList(), 1, 1, today).single().ticket

    @Test
    fun `a BookMyShow SMS, all in one line`() {
        val t = read("Booking ID WRK4SXH for Fighter (U/A) - Hindi (2D) at PVR: Forum Mall, Koramangala on Thu, 24 Dec, 2026 10:30 PM. Seat(s): EXECUTIVE-J1,J2 (2 Tickets) AUDI 4. Show this SMS at the counter. bookmyshow.com")
        assertEquals(TicketKind.EVENT, t.kind)
        assertEquals("Fighter", t.title)
        assertEquals("PVR: Forum Mall, Koramangala", t.place)
        assertEquals(day(12, 24) to 22 * 60 + 30, t.startDay to t.startMinute)
        assertEquals("WRK4SXH", t.ref)
        assertEquals(listOf("J1", "J2"), t.people.map { it.seat })
        assertEquals("Executive", t.travelClass)
        assertTrue(t.note, "Audi 4" in t.note && "Hindi" in t.note && "2D" in t.note)
    }

    @Test
    fun `the BookMyShow app's share, one thing a line, keeps its link`() {
        val t = read("Pushpa 2: The Rule (UA16+)\nTelugu, 2D\nSat, 26 Dec | 07:30 PM\nPVR: Orion Mall, Rajajinagar, Bengaluru\nAUDI 03\nPLATINUM - H12, H13\n2 Tickets\nBooking ID: TMZM2Y7\nhttps://in.bookmyshow.com/booking/TMZM2Y7")
        assertEquals("Pushpa 2: The Rule", t.title)
        assertEquals("PVR: Orion Mall, Rajajinagar, Bengaluru", t.place)
        assertEquals(day(12, 26) to 19 * 60 + 30, t.startDay to t.startMinute)
        assertEquals(listOf("H12", "H13"), t.people.map { it.seat })
        assertEquals("Platinum", t.travelClass)
        assertTrue(t.note, "https://in.bookmyshow.com/booking/TMZM2Y7" in t.note && "Audi 03" in t.note)
    }

    @Test
    fun `a District share`() {
        val t = read("Your tickets for Mufasa: The Lion King are confirmed!\nINOX: Garuda Mall, Bengaluru\nSun, 27 Dec 2026, 4:15 PM\nScreen 2 · Seats F7, F8\nBooking ID: DZ8F3K21\nOpen in District: https://www.district.in/movies/booking/DZ8F3K21")
        assertEquals("Mufasa: The Lion King", t.title)
        assertEquals("INOX: Garuda Mall, Bengaluru", t.place)
        assertEquals(day(12, 27) to 16 * 60 + 15, t.startDay to t.startMinute)
        assertEquals("DZ8F3K21", t.ref)
        assertEquals(listOf("F7", "F8"), t.people.map { it.seat })
        assertTrue(t.note, "Screen 2" in t.note)
    }

    @Test
    fun `District's share is a picture of the ticket, read with its QR`() {
        val text = "You’re all set for Spider-Man: Brand New Day! 🎟️ Here’s your ticket.\n\ndistrict\nBY ZOMATO\nSpider-Man: Brand New Day\nUA13+ English  3D\n" +
            "Monday 3 Aug  10:10 PM\nScan this QR code at theatre\nSCREEN 2\nOR - C26, C27\nPVR Aura Park Square, Whitefield, Bengaluru\nBooking ID: TQXAB12\n#SeeYouThere"
        val t = TicketReader.readAll(text, listOf("TQXAB12,18610,03-Aug-2026,22:10" to "QR_CODE"), 1, 1, today).single().ticket
        assertEquals(TicketKind.EVENT, t.kind)
        assertEquals("Spider-Man: Brand New Day", t.title)
        assertEquals("PVR Aura Park Square, Whitefield, Bengaluru", t.place)
        assertEquals(day(8, 3) to 22 * 60 + 10, t.startDay to t.startMinute)
        assertEquals("TQXAB12", t.ref)
        assertEquals(listOf("C26", "C27"), t.people.map { it.seat })
        assertEquals("OR", t.travelClass)
        assertTrue(t.note, "Screen 2" in t.note && "English" in t.note && "3D" in t.note)
        assertEquals("TQXAB12,18610,03-Aug-2026,22:10", t.code)
    }

    @Test
    fun `a day without its year takes the year its weekday fits`() {
        val t = read("You’re all set for Dune! Here’s your ticket.\ndistrict\nDune\nUA16+ English\nMonday 3 Aug  10:10 PM\nSCREEN 1\nC4\nINOX Mantri Square\nBooking ID: ZZ12345")
        assertEquals(day(8, 3), t.startDay)
    }

    @Test
    fun `a PVR booking with labels and the amount`() {
        val t = read("PVR Cinemas booking confirmed. Booking ID: 4521987. Movie: Interstellar (UA) English IMAX 2D. Cinema: PVR Phoenix Marketcity, Whitefield. Screen: IMAX. Seats: GOLD-F12,F13. Show: 28 Dec 2026, 09:45 PM. Amount: Rs.1,240.00")
        assertEquals("Interstellar", t.title)
        assertEquals("PVR Phoenix Marketcity, Whitefield", t.place)
        assertEquals(day(12, 28) to 21 * 60 + 45, t.startDay to t.startMinute)
        assertEquals("4521987", t.ref)
        assertEquals(listOf("F12", "F13"), t.people.map { it.seat })
        assertEquals("Gold", t.travelClass)
        assertEquals(124_000L, t.amountMinor)
    }

    @Test
    fun `nothing shared is lost, the whole text stays on the ticket`() {
        val text = "Booking ID WRK4SXH for Fighter (U/A) at PVR: Forum Mall on Thu, 24 Dec, 2026 10:30 PM. Seat(s): J1 AUDI 4. Free popcorn with code POP50"
        assertEquals(text, read(text).raw)
    }

    @Test
    fun `stays and buses aren't movies`() {
        assertFalse(MovieShare.looks("Zostel Kullu\nKullu District, Himachal\nCheck-in Sat 26 Dec\nBooking ID: ZS12345"))
        assertFalse(MovieShare.looks("redBus\nBoarding at Majestic, Platform 4\nSeats: L3, L4\nBooking ID TN8723"))
    }

    // Made-up bookings that look nothing like the big apps', so the reader isn't tuned to a few tickets.

    @Test
    fun `a single screen in a small town, in one SMS line`() {
        val t = read("Your tickets for Midnight Harbour (UA) are confirmed at Raj Talkies, Belgaum on Sat, 14 Mar 2026 at 6:30 PM. Seats: B4,B5. Booking ID: KQ93LP2")
        assertEquals("Midnight Harbour", t.title)
        assertEquals("Raj Talkies, Belgaum", t.place)
        assertEquals(day(3, 14) to 18 * 60 + 30, t.startDay to t.startMinute)
        assertEquals(listOf("B4", "B5"), t.people.map { it.seat })
        assertEquals("KQ93LP2", t.ref)
    }

    @Test
    fun `a cinema abroad, one thing a line, with no certificate`() {
        val t = read("Booking confirmed\nThe Quiet Orchard\nLumière Cineplex, Lyon\nScreen 3\nSun 8 Feb 2026, 20:15\nSeats: F7, F8\nBooking ID: LYN44821")
        assertEquals("The Quiet Orchard", t.title)
        assertEquals("Lumière Cineplex, Lyon", t.place)
        assertEquals(day(2, 8) to 20 * 60 + 15, t.startDay to t.startMinute)
        assertEquals(listOf("F7", "F8"), t.people.map { it.seat })
        assertTrue(t.note, "Screen 3" in t.note)
    }

    @Test
    fun `a theatre with the language after the film`() {
        val t = read("Booked 3 tickets for Kite Runner Returns - Tamil at Sree Balaji Theatre on 12 Jan 2027, 9:45 PM. Screen 1. Seats E10,E11,E12. Order ID 77810234")
        assertEquals("Kite Runner Returns", t.title)
        assertEquals("Sree Balaji Theatre", t.place)
        assertEquals(listOf("E10", "E11", "E12"), t.people.map { it.seat })
        assertTrue(t.note, "Tamil" in t.note)
    }
}
