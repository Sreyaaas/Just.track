package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MetroTest {
    /** The files the app ships, from app/src/main/assets/metro. */
    private fun city(name: String): MetroNetwork {
        val file = listOf("../app/src/main/assets/metro/$name.json", "app/src/main/assets/metro/$name.json").map(::File).first { it.exists() }
        return Metro.parse(file.readText())
    }

    private val shipped = Metro.CITIES.filter { c -> listOf("../app", "app").any { File("$it/src/main/assets/metro/$c.json").exists() } }

    @Test
    fun `every city's lines name only its own stations, each once`() {
        assertTrue(shipped.isNotEmpty())
        for (c in shipped) {
            val net = city(c)
            val ids = net.stations.map { it.id }
            assertEquals("$c has a station twice", ids.size, ids.toSet().size)
            for (line in net.lines) {
                assertTrue("${line.id} colour", Regex("#[0-9A-Fa-f]{6}").matches(line.color))
                line.segments.flatten().forEach { assertNotNull("$c ${line.id}: $it", net.station(it)) }
                // A ring or loop closes on a station it already passed (Delhi's Pink Line, Gurugram's Rapid Metro); nothing else repeats.
                line.segments.forEach { seg -> val open = if (seg.last() in seg.dropLast(1)) seg.dropLast(1) else seg; assertEquals("${line.id} repeats a stop", open.size, open.toSet().size) }
            }
            ids.forEach { id -> assertTrue("$c: $id is on no line", net.linesAt(id).isNotEmpty()) }
        }
    }

    @Test
    fun `every station reaches the rest of its line, and the main network hangs together`() {
        for (c in shipped) {
            val net = city(c)
            for (line in net.lines) {
                val ids = line.stationIds
                ids.drop(1).forEach { assertNotNull("$c ${line.id}: ${ids.first()} to $it", net.route(ids.first(), it)) }
            }
        }
        // Mumbai's Line 2B (Chembur – Mandale) isn't joined to the rest yet; everything else is.
        val mumbai = city("mumbai")
        val apart = mumbai.lines.first { it.id == "line-2b" }.stationIds.toSet()
        mumbai.stations.map { it.id }.filter { it !in apart && it != "versova" }.forEach { assertNotNull("mumbai: versova to $it", mumbai.route("versova", it)) }
        val delhi = city("delhi")
        delhi.stations.drop(1).forEach { assertNotNull("delhi: to ${it.id}", delhi.route(delhi.stations.first().id, it.id)) }
    }

    @Test
    fun `planning a ride for later`() {
        val net = city("bengaluru")
        val route = net.route("indiranagar", "mg-road")!!
        val ride = MetroTimes.minutes(route)
        // A weekday, 6 am now, leaving at 10:30.
        val leave = MetroTimes.leaveAt(net, route, 10 * 60 + 30, 3)!!
        assertTrue(leave.board in 10 * 60 + 30..10 * 60 + 45)
        assertEquals(leave.board + ride, leave.arrive)
        assertEquals(2, leave.later.size)
        assertTrue(leave.later.zipWithNext().all { (a, b) -> b > a } && leave.later.first() > leave.board)
        // Getting in by 10:45: the train makes it, the one after doesn't.
        val by = MetroTimes.arriveBy(net, route, 10 * 60 + 45, 3)!!
        assertTrue(by.arrive <= 10 * 60 + 45)
        assertTrue(by.later.all { it + ride > 10 * 60 + 45 })
        // Before the first train: the plan starts at the first one.
        val early = MetroTimes.leaveAt(net, route, 3 * 60, 3)!!
        assertTrue(early.board >= 4 * 60)
        // After the last: nothing tonight.
        assertEquals(null, MetroTimes.leaveAt(net, route, 23 * 60 + 59, 3)?.takeIf { it.board < 24 * 60 })
    }

    @Test
    fun `bengaluru exits come with gate letters and where they go`() {
        val net = city("bengaluru")
        assertTrue(net.stations.count { it.exits.isNotEmpty() } >= 60)
        val mg = net.station("mg-road")!!.exits
        assertTrue(mg.any { it.gate == "C" && it.towards == "Brigade Road" })
        net.stations.flatMap { it.exits }.forEach { assertTrue(it.gate.isNotBlank() && it.towards != "") }
    }

    @Test
    fun `bengaluru routes`() {
        val net = city("bengaluru")
        val purple = net.route("seetharampalya", "mg-road")!!
        assertEquals(listOf("purple"), purple.legs.map { it.line.id })
        assertEquals(0, purple.changes)
        // Indiranagar to Silk Board: Purple to Majestic, Green to RV Road, then Yellow.
        val across = net.route("indiranagar", "majestic")!!
        assertEquals(1, across.legs.size)
        val withChange = net.route("mg-road", "rv-road")!!
        assertEquals(listOf("purple", "green"), withChange.legs.map { it.line.id })
        assertEquals(listOf("majestic"), withChange.changeAt)
    }

    @Test
    fun `mumbai routes`() {
        val net = city("mumbai")
        val one = net.route("ghatkopar", "versova")!!
        assertEquals(listOf("line-1"), one.legs.map { it.line.id })
        assertEquals(11, one.stops)
        assertEquals(listOf("line-1", "line-3"), net.route("ghatkopar", "cuffe-parade")!!.legs.map { it.line.id })
        // Line 1 to the Red line is a walk across from Western Express Highway to Gundavali.
        val red = net.route("ghatkopar", "dahisar-east")!!
        assertTrue(red.walks.values.any { it.from == "western-express-highway" && it.to == "gundavali" })
    }

    @Test
    fun `delhi routes`() {
        val net = city("delhi")
        val yellow = net.route("rajiv-chowk", "kashmere-gate")!!
        assertEquals(listOf("yellow"), yellow.legs.map { it.line.id })
        assertEquals(1, net.route("rajiv-chowk", "mandi-house")!!.legs.size)
    }

    @Test
    fun `official fares for real routes`() {
        val blr = city("bengaluru")
        assertEquals(30, MetroTimes.fare(blr, blr.route("majestic", "mg-road")!!)!!.fare) // 4.3 km
        assertEquals(90, MetroTimes.fare(blr, blr.route("challaghatta", "whitefield")!!)!!.fare) // the cap
        val bom = city("mumbai")
        // Line 7 and Line 9 are priced apart at Dahisar East, on one ticket: ₹30 + ₹20.
        val red = MetroTimes.fare(bom, bom.route("gundavali", "kashigaon")!!)!!
        assertEquals(50, red.fare)
        assertEquals(1, red.tickets)
        // Line 1 and Line 3 are different operators: two tickets.
        assertEquals(2, MetroTimes.fare(bom, bom.route("ghatkopar", "cuffe-parade")!!)!!.tickets)
        val del = city("delhi")
        val yellow = del.route("rajiv-chowk", "kashmere-gate")!!
        assertTrue(MetroTimes.fare(del, yellow)!!.fare in listOf(21, 32))
        // Sundays are a slab cheaper, and off-peak cards take 20% off in all.
        assertTrue(MetroTimes.fare(del, yellow, sunday = true)!!.fare < MetroTimes.fare(del, yellow)!!.fare)
        assertEquals(54, MetroTimes.fare(del, del.route("new-delhi", "delhi-aerocity")!!)!!.fare)
        assertEquals(20, MetroTimes.fare(del, del.route("sikanderpur-rapid", "cyber-city")!!)!!.fare)
    }

    @Test
    fun `finding a station from what people type`() {
        val net = city("bengaluru")
        assertEquals("seetharampalya", net.findStation("Seetharampalya")?.id)
        assertEquals("seetharampalya", net.findStation("seetharam")?.id)
        assertEquals("mg-road", net.findStation("M.G. Road")?.id)
        assertEquals("majestic", net.findStation("kempegowda")?.id)
        assertEquals("sg-palya", net.findStation("tavarekere")?.id)
        assertNull(net.findStation("xyzzy"))
        // Spelt as it sounds.
        assertEquals("singayyanapalya", net.findStation("singanallapalli")?.id)
        assertEquals("whitefield", net.findStation("whitefeild")?.id)
        assertEquals(MetroNote.Stops(toId = "singayyanapalya"), MetroNote.read("metro to singanallapalli", net))
    }

    @Test
    fun `reading a note`() {
        val net = city("bengaluru")
        assertEquals(MetroNote.Stops(toId = "seetharampalya"), MetroNote.read("metro to seetharampalya", net))
        assertEquals(MetroNote.Stops("majestic", "mg-road"), MetroNote.read("Majestic to MG Road 40", net))
        assertEquals(MetroNote.Stops("indiranagar", "majestic"), MetroNote.read("indiranagar → majestic", net))
        assertEquals(MetroNote.Stops(fromId = "indiranagar"), MetroNote.read("metro from indiranagar", net))
        assertEquals(MetroNote.Stops(), MetroNote.read("lunch", net))
    }

    @Test
    fun `a ride's note names its route`() {
        val net = city("bengaluru")
        val want = "Metro · Indiranagar → MG Road"
        fun note(n: String) = MetroNote.rideNote(n, "Indiranagar", "MG Road", net)
        assertEquals(want, note(""))
        assertEquals(want, note("metro"))
        assertEquals(want, note("Metro 40"))
        assertEquals(want, note("metro to seetharampalya"))
        assertEquals(want, note("Metro · Majestic → Whitefield"))
        assertEquals(want, note("mg road"))
        assertEquals("$want · with Ravi", note("with Ravi"))
        assertEquals("$want · with Ravi", note("Metro · Majestic → Whitefield · with Ravi"))
    }

    @Test
    fun `habits rank routes, go back the other way and know the fare`() {
        val a = "bengaluru:indiranagar"
        val b = "bengaluru:mg-road"
        val c = "bengaluru:majestic"
        val rides = listOf(
            MetroHabits.Ride(a, b, 100, 9, 3000),
            MetroHabits.Ride(b, a, 100, 19, 3000),
            MetroHabits.Ride(a, b, 101, 9, 3000),
            MetroHabits.Ride(b, a, 101, 19, 3500),
            MetroHabits.Ride(a, c, 60, 12, 4000),
        )
        val morning = MetroHabits.routes(rides, today = 102, hour = 8)
        assertEquals(MetroHabits.Route(a, b, 4), morning.first())
        assertEquals(b, MetroHabits.routes(rides, today = 102, hour = 18).first().from)
        // Gone out this morning: the way back is offered.
        val back = MetroHabits.routes(rides + MetroHabits.Ride(a, b, 102, 9, 3000), today = 102, hour = 10)
        assertEquals(b, back.first().from)
        assertEquals(3000L, MetroHabits.usualFare(rides, b, a))
        assertEquals(a, MetroHabits.usualStart(rides, 8))
    }
}
