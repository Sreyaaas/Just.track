package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetroTimesTest {
    private val red = MetroLine(
        id = "red", name = "Red", color = "#FF0000", firstTrain = "06:00", lastTrain = "23:00", peakEveryMin = 4, offPeakEveryMin = 10,
        segments = listOf(listOf("a", "b", "c", "d")), km = listOf(listOf(0.0, 1.1, 2.2, 5.5)),
    )
    private val blue = MetroLine(id = "blue", name = "Blue", color = "#0000FF", firstTrain = "06:00", lastTrain = "23:00", segments = listOf(listOf("c", "x")), km = listOf(listOf(0.0, 3.0)))
    private val net = MetroNetwork(
        city = "t", name = "Test", lines = listOf(red, blue),
        stations = listOf("a", "b", "c", "d", "x").map { MetroStation(it, it.uppercase()) },
        fareTables = listOf(MetroFareTable("one", listOf("red", "blue"), slabs = listOf(MetroFareSlab(2.0, fare = 10), MetroFareSlab(5.0, fare = 20), MetroFareSlab(null, fare = 30)), cardDiscountPct = 10.0)),
        peakHours = listOf("08:00-11:00"),
        sundayFirstTrain = "07:00",
    )

    @Test
    fun `fare goes by the distance of the whole ride, across a change on one fare system`() {
        assertEquals(10, MetroTimes.fare(net, net.route("a", "b")!!)!!.fare)
        assertEquals(30, MetroTimes.fare(net, net.route("a", "d")!!)!!.fare) // 5.5 km
        val across = MetroTimes.fare(net, net.route("a", "x")!!)!! // 2.2 + 3.0 km, one ticket
        assertEquals(1, across.tickets)
        assertEquals(30, across.fare)
        assertEquals(27, across.cardFare)
    }

    @Test
    fun `next train counts from the first train, every few minutes, later down the line`() {
        val leg = net.route("c", "d")!!.legs.single()
        // c is 2.2 km from a: trains get there 4 minutes after they leave.
        val first = MetroTimes.nextTrain(net, leg, minute = 5 * 60, day = 2)
        assertEquals(MetroTimes.NextTrain.First(6 * 60 + 4), first)
        val peak = MetroTimes.nextTrain(net, leg, minute = 9 * 60 + 1, day = 2) as MetroTimes.NextTrain.Running
        assertEquals(4, peak.everyMin)
        assertTrue(peak.inMin in 0..4)
        val offPeak = MetroTimes.nextTrain(net, leg, minute = 14 * 60, day = 2) as MetroTimes.NextTrain.Running
        assertEquals(10, offPeak.everyMin)
        assertTrue(MetroTimes.nextTrain(net, leg, minute = 23 * 60 + 30, day = 2) is MetroTimes.NextTrain.Done)
        // Sundays start later, and aren't peak.
        assertEquals(MetroTimes.NextTrain.First(7 * 60 + 4), MetroTimes.nextTrain(net, leg, minute = 6 * 60 + 30, day = 7))
    }

    @Test
    fun `just after midnight it is still last night`() {
        val late = red.copy(lastTrain = "23:59")
        val city = net.copy(lines = listOf(late, blue))
        val leg = city.route("c", "d")!!.legs.single()
        // The 23:59 gets to c at 00:03.
        assertTrue(MetroTimes.nextTrain(city, leg, minute = 1, day = 3) is MetroTimes.NextTrain.Running)
        assertEquals(MetroTimes.NextTrain.Done(6 * 60 + 4, today = true), MetroTimes.nextTrain(city, leg, minute = 30, day = 3))
        assertEquals(MetroTimes.NextTrain.First(6 * 60 + 4), MetroTimes.nextTrain(city, leg, minute = 4 * 60, day = 3))
        // A last train after midnight, too.
        val later = net.copy(lines = listOf(red.copy(lastTrain = "00:30"), blue))
        val l = later.route("c", "d")!!.legs.single()
        assertTrue(MetroTimes.nextTrain(later, l, minute = 20, day = 1) is MetroTimes.NextTrain.Running)
        // Planning an early arrival still finds the first trains.
        assertTrue(MetroTimes.arriveBy(net, net.route("a", "d")!!, 6 * 60 + 40, 3)!!.board >= 6 * 60)
        assertTrue(MetroTimes.departures(city, leg, 150, 380, 3).first() >= 6 * 60 + 4)
    }

    @Test
    fun `going the other way, trains come from the other end`() {
        val back = net.route("c", "a")!!.legs.single()
        // From d, 3.3 km back to c: 6 minutes.
        assertEquals(MetroTimes.NextTrain.First(6 * 60 + 6), MetroTimes.nextTrain(net, back, minute = 5 * 60, day = 3))
    }

    @Test
    fun `time and distance`() {
        val r = net.route("a", "x")!!
        assertEquals(5.2, MetroTimes.km(r), 0.001)
        assertTrue(MetroTimes.minutes(r) in 12..20)
        assertEquals("05:07", MetroTimes.clock(5 * 60 + 7))
    }
}
