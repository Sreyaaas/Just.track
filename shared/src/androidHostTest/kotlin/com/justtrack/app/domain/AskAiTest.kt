package com.justtrack.app.domain

import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.SideJobEntity
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class AskAiTest {
    private val answer = """
        Sure! Here are the places from the reel:

        1. **Place:** Third Wave Coffee
        **Type:** Cafe
        - City: Bengaluru
        - Area: Indiranagar
        Cost: ₹600 for two
        Must try: Hot chocolate, croissant
        Hours: 8:00 AM to 11:00 PM
        Tip: N/A
        Link: [the reel](https://www.instagram.com/reel/abc/)

        2. **Place:** Nandi Hills
        Type: Sight
        City: Chikkaballapur, Karnataka
        Best time: Sunrise
    """.trimIndent()

    @Test
    fun `one reel gives several places`() {
        val places = PlaceAi.read(answer, "https://insta.example/x")
        assertEquals(listOf("Third Wave Coffee", "Nandi Hills"), places.map { it.name })
        assertEquals(PlaceKind.CAFE, places[0].kind)
        assertEquals("https://www.instagram.com/reel/abc/", places[0].url)
        assertEquals("8:00 AM to 11:00 PM", places[0].about.hours)
        assertEquals("", places[0].about.tip)
        assertEquals("Chikkaballapur", places[1].city)
        assertEquals("https://insta.example/x", places[1].url)
    }

    @Test
    fun `only a real answer looks like one`() {
        assertTrue(PlaceAi.looksLikeAnswer(answer))
        assertFalse(PlaceAi.looksLikeAnswer("Place: the usual, see you at 8"))
        assertFalse(PlaceAi.looksLikeAnswer("I can't open that link. Could you send a screenshot?"))
        assertTrue(PlaceAi.read("I can't open that link: send a screenshot").isEmpty())
    }

    @Test
    fun `filling in keeps your name note and plan`() {
        val mine = PlaceEntity(name = "Third Wave Coffee", note = "With Asha").with(PlaceFacts(planDay = 5, tip = "Sit upstairs"))
        val out = PlaceAi.fill(mine, answer)!!
        assertEquals("With Asha", out.note)
        assertEquals(5L, out.about.planDay)
        assertEquals("Sit upstairs", out.about.tip)
        assertEquals("Indiranagar", out.about.area)
    }

    @Test
    fun `a job from one line`() {
        // 22 Dec 2026, a Tuesday.
        val today = OnMe.epochDay(2026, 12, 22)
        val job = JobAi.quick("Logo for Asha 8000 due friday", today, "INR")!!
        assertEquals("Asha", job.client)
        assertEquals("Logo", job.work)
        assertEquals(800_000L, job.amountMinor)
        assertEquals(today + 3, job.dueEpochDay)
        assertEquals(1_250_000L, JobAi.quick("landing page for riya, ₹12.5k", today, "INR")!!.amountMinor)
        assertEquals("Riya", JobAi.quick("landing page for riya, ₹12.5k", today, "INR")!!.client)
        assertNull(JobAi.quick("logo for Asha by 28 dec", today, "INR"))
    }

    @Test
    fun `jobs from a chat`() {
        val jobs = JobAi.read("Client: Café Mocha\nWork: Menu design\nAmount: 12,000\nCurrency: INR\nPayment due: 2027-01-05\nNotes: ", "INR")
        assertEquals(1_200_000L, jobs.single().amountMinor)
        assertEquals(OnMe.epochDay(2027, 1, 5), jobs.single().dueEpochDay)
    }

    @Test
    fun `the clock adds up and gives a rate`() {
        val hour = 3_600_000L
        val clock = JobFacts(workedMinutes = 60).started(0L)
        assertEquals(180L, clock.minutesAt(2 * hour))
        val job = SideJob(SideJobEntity(client = "A", amountMinor = 900_000).with(clock.stopped(2 * hour)), 0, 0, emptyList(), emptyList())
        assertEquals(300_000L, job.hourlyMinor(9 * hour))
    }

    @Test
    fun `tax held back is not still owed`() {
        val job = SideJob(SideJobEntity(client = "A", amountMinor = 1_000_000).with(JobFacts(tdsMinor = 100_000)), 900_000, 0, emptyList(), emptyList())
        assertEquals(0L, job.leftMinor)
        assertEquals(SideJob.Stage.PAID, job.stage)
    }

    @Test
    fun `promises both ways`() {
        val got = OnMeAi.read("Promise: Send the photos\nWho: Ravi\nWhose: them\nBy: 2026-12-24\nTime: 17:30\n\nPromise: fill the form.\nWho: Asha\nWhose: me")
        assertEquals(OnMeWay.ON_THEM, got[0].way)
        assertEquals(17 * 60 + 30, got[0].dueMinute)
        assertEquals("Fill the form", got[1].what)
        assertNull(got[1].dueDay)
    }
}
