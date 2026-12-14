package com.justtrack.app.domain

import com.justtrack.app.domain.MovieOuting.Plan
import com.justtrack.app.domain.MovieOuting.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieOutingTest {
    @Test
    fun `tickets and fees split evenly, snacks only between who had them`() {
        val split = MovieOuting.split(Plan(friends = listOf("Rahul", "Priya"), ticketsMinor = 900_00, feesMinor = 90_00, snacksMinor = 400_00, snackers = setOf("Me", "Rahul")))
        assertEquals(mapOf("Rahul" to 530_00L, "Priya" to 330_00L), split.shares)
        assertEquals(530_00L, split.mineMinor)
    }

    @Test
    fun `odd paise stay with you and nothing is lost`() {
        val split = MovieOuting.split(Plan(friends = listOf("A", "B"), ticketsMinor = 100_00, feesMinor = 1))
        assertEquals(mapOf("A" to 33_33L, "B" to 33_33L), split.shares)
        assertEquals(100_01L, split.mineMinor + split.owedMinor)
    }

    @Test
    fun `a friend you treat owes nothing and their part is yours`() {
        val split = MovieOuting.split(Plan(friends = listOf("Rahul", "Priya"), ticketsMinor = 600_00, treated = setOf("priya")))
        assertEquals(mapOf("Rahul" to 200_00L), split.shares)
        assertEquals(400_00L, split.mineMinor)
    }

    @Test
    fun `names are tidied, duplicates and you are dropped, and the sum always holds`() {
        val split = MovieOuting.split(Plan(friends = listOf(" rahul ", "Rahul", "me", "A,B", ""), ticketsMinor = 777_77, snacksMinor = 123_45, feesMinor = 9_99, snackers = setOf("nobody here")))
        assertEquals(setOf("rahul", "A B"), split.shares.keys)
        assertEquals(911_21L, split.mineMinor + split.owedMinor)
        assertTrue(split.shares.values.all { it > 0L })
    }

    @Test
    fun `nobody else came means nothing is owed`() {
        val split = MovieOuting.split(Plan(friends = emptyList(), ticketsMinor = 300_00, snacksMinor = 200_00))
        assertTrue(split.shares.isEmpty())
        assertEquals(500_00L, split.mineMinor)
    }

    @Test
    fun `a booking confirmation is read for platform, theatre, seats and amounts`() {
        val text = """
            Your booking is confirmed! BookMyShow
            Dune: Part Two (UA) - English
            PVR: Orion Mall, Bengaluru
            3 Tickets  Recliner - H7, H8, H9
            Ticket price: Rs. 1,050.00
            Convenience fees ₹ 94.40
            F&B: ₹ 420
            Amount Paid: ₹1,564.40
        """.trimIndent()
        val booking = MovieOuting.read(text)
        assertEquals(Platform.BOOKMYSHOW, booking.platform)
        assertTrue(booking.theatre, booking.theatre.startsWith("PVR"))
        assertEquals(3, booking.seats)
        assertEquals(1050_00L, booking.ticketsMinor)
        assertEquals(94_40L, booking.feesMinor)
        assertEquals(420_00L, booking.snacksMinor)
        assertEquals(1564_40L, booking.totalMinor)
    }

    @Test
    fun `with only a total, tickets are what's left after fees`() {
        val booking = MovieOuting.read("District by Zomato\n2 seats at INOX Garuda\nBooking fee Rs 60\nTotal ₹ 760")
        assertEquals(Platform.DISTRICT, booking.platform)
        assertEquals(2, booking.seats)
        assertEquals(700_00L, booking.ticketsMinor)
        assertEquals(760_00L, booking.totalMinor)
    }

    @Test
    fun `nonsense reads as nothing`() {
        assertEquals(MovieOuting.Booking(), MovieOuting.read(""))
        assertEquals(0L, MovieOuting.read("hello there").totalMinor)
    }
}
