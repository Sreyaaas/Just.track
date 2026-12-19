package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A return trip or a connection saves as one ticket per journey. */
class TicketJourneysTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate(y, m, d).toEpochDays().toLong()
    private val today = day(2026, 2, 10)
    private fun all(text: String, codes: List<Pair<String, String>> = emptyList()) = TicketReader.readAll(text, codes, 100L, 1L, today)

    @Test
    fun `a return flight booking is two tickets`() {
        val r = all("""
            IndiGo booking confirmed
            PNR: X7K2QA
            Onward Flight
            6E 2134  BLR → GOI
            Sat, 14 Mar 2026  06:15 - 07:40
            Return Flight
            6E 5021  GOI → BLR
            Sun, 22 Mar 2026  19:10 - 20:30
            Passenger: Asha Rao
            Total Fare: ₹ 9,840
        """.trimIndent())
        assertEquals(2, r.size)
        val (a, b) = r.map { it.ticket }
        assertEquals("BLR" to "GOI", a.fromCode to a.toCode)
        assertEquals("GOI" to "BLR", b.fromCode to b.toCode)
        assertEquals(day(2026, 3, 14) to 6 * 60 + 15, a.startDay to a.startMinute)
        assertEquals(7 * 60 + 40, a.endMinute)
        assertEquals(day(2026, 3, 22) to 19 * 60 + 10, b.startDay to b.startMinute)
        assertTrue(a.title, a.title.endsWith("6E 2134"))
        assertTrue(b.title, b.title.endsWith("6E 5021"))
        assertEquals("X7K2QA" to "X7K2QA", a.ref to b.ref)
        assertEquals(listOf("Asha Rao"), b.passengers)
        assertEquals(984000L to 0L, a.amountMinor to b.amountMinor)
        assertTrue(a.note.contains("all 2 journeys"))
        assertEquals(100L to 101L, a.id to b.id)
        assertEquals(listOf(0, 1), r.map { it.leg })
        // The same booking ID on the other journey isn't a duplicate.
        assertEquals(null, Tickets.duplicateOf(b, listOf(a)))
        assertEquals(a, Tickets.duplicateOf(a.copy(id = 5), listOf(a)))
        // The same bus booked twice, for other people: its own ticket.
        assertEquals(null, Tickets.duplicateOf(a.copy(id = 6, ref = a.ref + "X"), listOf(a)))
        assertEquals(null, Tickets.duplicateOf(a.copy(id = 7, ref = "", seat = "S9"), listOf(a.copy(ref = "", seat = "L3"))))
    }

    @Test
    fun `a connection by flight number`() {
        val r = all("""
            Air India booking
            PNR: AB12CD
            Date of Journey: 14 Mar 2026
            BLR → BOM
            AI 504   06:00 - 07:45
            Layover 1h 30m in Mumbai
            BOM → DEL
            AI 887   09:15 - 11:20
            Passenger Name: Ravi Kumar
        """.trimIndent())
        assertEquals(2, r.size)
        assertEquals(listOf("BLR" to "BOM", "BOM" to "DEL"), r.map { it.ticket.fromCode to it.ticket.toCode })
        assertEquals(listOf(6 * 60, 9 * 60 + 15), r.map { it.ticket.startMinute })
        assertEquals(listOf(day(2026, 3, 14), day(2026, 3, 14)), r.map { it.ticket.startDay })
    }

    @Test
    fun `a return train with its own PNR`() {
        val r = all("""
            IRCTC
            Onward Journey
            PNR No.: 4512345678
            Train No./Name: 12627/KARNATAKA EXP
            From: KSR BENGALURU (SBC)   To: NEW DELHI (NDLS)
            Date of Journey: 05-Mar-2026
            Return Journey
            PNR No.: 2298765432
            Train No./Name: 12628/KARNATAKA EXP
            From: NEW DELHI (NDLS)   To: KSR BENGALURU (SBC)
            Date of Journey: 12-Mar-2026
        """.trimIndent())
        assertEquals(2, r.size)
        assertEquals(listOf("4512345678", "2298765432"), r.map { it.ticket.ref })
        assertEquals(listOf("12627 Karnataka Exp", "12628 Karnataka Exp"), r.map { it.ticket.title })
        assertEquals(listOf(day(2026, 3, 5), day(2026, 3, 12)), r.map { it.ticket.startDay })
    }

    @Test
    fun `a boarding pass for two flights`() {
        fun leg(pnr: String, from: String, to: String, flight: String, doy: String, seat: String, seq: String) =
            pnr.padEnd(7) + from + to + "6E ".padEnd(3) + flight.padEnd(5) + doy + "Y" + seat + seq + " " + "1" + "00"
        val code = "M2" + "SHARMA/RAHUL MR".padEnd(20) + "E" + leg("ABC123", "BLR", "BOM", "2134", "045", "012A", "0001") + leg("ABC123", "BOM", "DEL", "5021", "045", "003C", "0002")
        val r = all("", listOf(code to "PDF_417"))
        assertEquals(2, r.size)
        assertEquals(listOf("BLR" to "BOM", "BOM" to "DEL"), r.map { it.ticket.fromCode to it.ticket.toCode })
        assertEquals(listOf("12A", "3C"), r.map { it.ticket.seat })
        assertEquals(listOf("Rahul Sharma"), r[1].ticket.passengers)
    }

    @Test
    fun `an AI's list of journeys`() {
        val r = all("""{"ref":"X7K2QA","travellers":[{"name":"Asha Rao"}],"tickets":[
            {"kind":"flight","title":"IndiGo 6E 2134","from_code":"BLR","to_code":"GOI","start":"2026-03-14 06:15"},
            {"kind":"flight","title":"IndiGo 6E 5021","from_code":"GOI","to_code":"BLR","start":"2026-03-22 19:10"}]}""")
        assertEquals(2, r.size)
        assertEquals(listOf("X7K2QA", "X7K2QA"), r.map { it.ticket.ref })
        assertEquals(listOf("Asha Rao"), r[1].ticket.passengers)
    }

    @Test
    fun `one journey stays one ticket`() {
        assertEquals(1, all("""
            IndiGo
            PNR: X7K2QA
            Flight: 6E 2134
            From: Bengaluru (BLR)   To: Goa (GOI)
            Departure: 14 Mar 2026, 06:15
            Return policy: no refund within 24 hours
        """.trimIndent()).size)
        assertEquals(1, all("""
            Zostel Goa (Anjuna)
            Booking ID: ZST29384756
            Check-in: 20 Mar 2026
            Check-out: 23 Mar 2026
        """.trimIndent()).size)
    }

    @Test
    fun `an AI's answer for several bookings at once`() {
        val answer = "Here you go:\n```json\n" + """[
          {"kind":"train","title":"12627 Karnataka Express","from":"KSR Bengaluru","from_code":"SBC","to":"New Delhi","to_code":"NDLS",
           "start":"2026-03-05 19:20","end":"2026-03-07 09:00","ref":"4512345678","ref_label":"PNR","class":"Sleeper (SL)",
           "travellers":[{"name":"Asha Rao","seat":"S5/41","detail":"28 F CNF"},{"name":"Ravi Kumar","seat":"S5/42","detail":"30 M CNF"}],"amount":1840},
          {"kind":"stay","title":"Zostel Delhi","start":"2026-03-07 12:00","end":"2026-03-10 10:00","ref":"ZST1234","ref_label":"Booking ID",
           "class":"6 Bed Mixed Dorm","travellers":[{"name":"Asha Rao"},{"name":"Ravi Kumar"}],"address":"5 Arakashan Rd, Paharganj, New Delhi 110055",
           "phone":"+91 98100 00000","rooms":1,"amount":2400,"note":"Pay at the property"},
          {"kind":"bus","title":"NueGo","from":"Delhi","to":"Jaipur","start":"2026-03-10 14:00","end":"2026-03-10 19:30","ref":"NG55AA",
           "travellers":[{"name":"Asha Rao","seat":"12"},{"name":"Ravi Kumar","seat":"13"}],"amount":1100}
        ]""" + "\n```"
        val r = all(answer)
        assertEquals(3, r.size)
        assertEquals(listOf(TicketKind.TRAIN, TicketKind.STAY, TicketKind.BUS), r.map { it.ticket.kind })
        assertEquals(listOf(100L, 101L, 102L), r.map { it.ticket.id })
        val (train, stay, bus) = r.map { it.ticket }
        assertEquals("S5/41, S5/42", train.seat)
        assertEquals(day(2026, 3, 7) to 9 * 60, train.endDay to train.endMinute)
        assertEquals("5 Arakashan Rd, Paharganj, New Delhi 110055", stay.address)
        assertEquals(1, stay.rooms)
        assertEquals("+91 98100 00000", stay.phone)
        assertEquals(listOf("12", "13"), bus.people.map { it.seat })
        assertEquals(110000L, bus.amountMinor)
        assertTrue(r.all { TicketReader.problems(it.ticket, today).isEmpty() })
        // One ticket in an array is one ticket.
        assertEquals(1, all("[" + answer.substringAfter("[").substringBefore("},") + "}]").size)
    }
}
