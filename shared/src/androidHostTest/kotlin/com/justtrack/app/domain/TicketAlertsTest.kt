package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketAlertsTest {
    private val day = 20_812L // Fri 25 Dec 2026
    private val bus = Ticket(1, TicketKind.BUS, title = "zingbus plus", from = "Delhi", to = "Manali", startDay = day, startMinute = 21 * 60 + 15,
        endDay = day + 1, endMinute = 8 * 60 + 30, seat = "31, 32", ref = "ZB1", refLabel = "PNR", address = "Kashmere Gate ISBT, Counter 28", code = "QR")
    private val stay = Ticket(2, TicketKind.STAY, title = "Zostel Old Manali", startDay = day + 1, startMinute = 13 * 60, endDay = day + 4, endMinute = 11 * 60, rooms = 2)
    private val show = Ticket(3, TicketKind.EVENT, title = "Spider-Man", startDay = day + 2, startMinute = 22 * 60 + 10, address = "PVR Aura Park Square, Whitefield", seat = "C26, C27")
    private val flight = Ticket(4, TicketKind.FLIGHT, title = "IndiGo 6E 941", fromCode = "BLR", toCode = "AGR", startDay = day - 1, startMinute = 11 * 60 + 5, endMinute = 13 * 60 + 45)
    private fun at(d: Long, h: Int, m: Int = 0) = d * TicketAlerts.DAY + h * 60 + m

    @Test
    fun `a bus, the evening before, then time to leave`() {
        val a = TicketAlerts.plan(listOf(bus), TicketAlerts.Settings(), at(day - 2, 9))
        assertEquals(listOf(at(day - 1, 20), at(day, 20, 15)), a.map { it.at })
        assertEquals("Tomorrow: Bus Delhi → Manali", a[0].title)
        assertTrue(a[0].text, "Leaves 21:15" in a[0].text && "Kashmere Gate ISBT" in a[0].text && "Seats 31, 32" in a[0].text)
        assertEquals("Time to leave: Bus Delhi → Manali", a[1].title)
        assertTrue("Tap for the QR" in a[1].text)
    }

    @Test
    fun `a flight leaves three hours ahead, and each lead can be changed`() {
        assertEquals(at(day - 1, 8, 5), TicketAlerts.plan(listOf(flight), TicketAlerts.Settings(dayBefore = false), 0).single().at)
        assertEquals(at(day - 1, 9, 5), TicketAlerts.plan(listOf(flight), TicketAlerts.Settings(dayBefore = false, flightLead = 120), 0).single().at)
    }

    @Test
    fun `a stay, the morning of check-in and of check-out`() {
        val a = TicketAlerts.plan(listOf(stay), TicketAlerts.Settings(stayMorningMinute = 8 * 60), 0)
        assertEquals(listOf(TicketAlerts.Kind.CHECK_IN to at(day + 1, 8), TicketAlerts.Kind.CHECK_OUT to at(day + 4, 8)), a.map { it.kind to it.at })
        assertTrue(a[0].text, "Check-in from 13:00" in a[0].text && "2 rooms" in a[0].text)
        assertTrue(a[1].text, "by 11:00" in a[1].text)
    }

    @Test
    fun `a show an hour before, at the cinema`() {
        val a = TicketAlerts.plan(listOf(show), TicketAlerts.Settings(dayBefore = false), 0).single()
        assertEquals(at(day + 2, 21, 10), a.at)
        assertEquals("Spider-Man starts in 1 hour", a.title)
        assertTrue(a.text, "PVR Aura Park Square" in a.text)
    }

    @Test
    fun `nothing in the past, nothing when turned off, nothing without a day`() {
        assertEquals(1, TicketAlerts.plan(listOf(bus), TicketAlerts.Settings(), at(day, 9)).size)
        assertTrue(TicketAlerts.plan(listOf(bus), TicketAlerts.Settings(on = false), 0).isEmpty())
        assertTrue(TicketAlerts.plan(listOf(bus.copy(startDay = null)), TicketAlerts.Settings(), 0).isEmpty())
    }

    @Test
    fun `the trip day by day`() {
        val days = TripTimeline.of(listOf(show, stay, bus, flight))
        assertEquals(listOf(day - 1, day, day + 1, day + 2, day + 4), days.map { it.day })
        assertEquals(listOf("Flight BLR → AGR", "Arrive AGR"), days[0].items.map { it.title })
        assertEquals(listOf("Bus Delhi → Manali"), days[1].items.map { it.title })
        assertEquals(listOf("Arrive Manali", "Check in · Zostel Old Manali"), days[2].items.map { it.title })
        assertEquals("Spider-Man", days[3].items.single().title)
        assertEquals("Check out · Zostel Old Manali", days[4].items.single().title)
    }

    @Test
    fun `two bookings on one bus are one line, and a landing past midnight goes on the next day`() {
        val other = bus.copy(id = 9, seat = "36, 35")
        val days = TripTimeline.of(listOf(bus, other, flight.copy(startMinute = 22 * 60 + 20, endMinute = 15)))
        val busDay = days.first { it.day == day }
        assertEquals("zingbus plus · Seats 31, 32, 36, 35", busDay.items.single { it.title == "Bus Delhi → Manali" }.detail)
        assertEquals(1, days.first { it.day == day + 1 }.items.count { it.title == "Arrive Manali" })
        assertEquals(day, days.first { d -> d.items.any { it.title == "Arrive AGR" } }.day)
        assertEquals(2, TicketAlerts.plan(listOf(bus, other), TicketAlerts.Settings(), 0).size)
    }
}
