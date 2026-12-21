package com.justtrack.app.domain

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class OnMeTest {
    // Sunday 20 Dec 2026.
    private val today = OnMe.epochDay(2026, 12, 20)

    /** A plain UTC clock: day and minute straight to millis. */
    private val at: (Long, Int) -> Long = { day, minute -> day * 86_400_000L + minute * 60_000L }

    @Test
    fun calendarMaths() {
        assertEquals(0L, OnMe.epochDay(1970, 1, 1))
        assertEquals(6, OnMe.weekdayOf(today)) // Sunday
        assertEquals(today + 1, OnMe.nextWeekday(today, 0, sameDayCounts = false)) // Monday
        assertEquals(today + 7, OnMe.nextWeekday(today, 6, sameDayCounts = false))
        assertEquals(today, OnMe.nextWeekday(today, 6, sameDayCounts = true))
    }

    @Test
    fun readsWhoAskedWhatAndWhen() {
        val d = OnMe.read("Vishal told me to fill this application form and send it on the portal tomorrow", today)
        assertEquals("Vishal", d.who)
        assertEquals(OnMeWay.ON_ME, d.way)
        assertEquals(today + 1, d.dueDay)
        assertNull(d.dueMinute)
        assertEquals("Fill this application form and send it on the portal", d.what)
    }

    @Test
    fun readsATimeAndALink() {
        val d = OnMe.read("Asha asked me to send the deck by friday 5pm https://portal.example.com/apply", today)
        assertEquals("Asha", d.who)
        assertEquals(OnMe.nextWeekday(today, 4, false), d.dueDay)
        assertEquals(17 * 60, d.dueMinute)
        assertEquals("https://portal.example.com/apply", d.link)
        assertEquals("Send the deck", d.what)
    }

    @Test
    fun knownPeopleInShortLowercaseNotes() {
        val d = OnMe.read("vishal form portal tmrw", today, people = listOf("Vishal K", "Asha"))
        assertEquals("Vishal K", d.who)
        assertEquals(today + 1, d.dueDay)
        assertEquals("Form portal", d.what)
    }

    @Test
    fun somethingOnThem() {
        val d = OnMe.read("Ravi said he'll send the photos by monday", today)
        assertEquals("Ravi", d.who)
        assertEquals(OnMeWay.ON_THEM, d.way)
        assertEquals(today + 1, d.dueDay)
        assertEquals("Send the photos", d.what)
        val w = OnMe.read("waiting on Priya to return the book", today)
        assertEquals(OnMeWay.ON_THEM, w.way)
        assertEquals("Priya", w.who)
        assertEquals("Return the book", w.what)
    }

    @Test
    fun datesAndWords() {
        assertEquals(today, OnMe.read("pay rent tonight", today).dueDay)
        assertEquals(OnMe.TONIGHT, OnMe.read("pay rent tonight", today).dueMinute)
        assertEquals(today + 2, OnMe.read("call bank day after", today).dueDay)
        assertEquals(today + 5, OnMe.read("renew passport in 5 days", today).dueDay)
        assertEquals(OnMe.epochDay(2026, 12, 25), OnMe.read("gift for mum by 25 dec", today).dueDay)
        assertEquals(OnMe.epochDay(2027, 1, 3), OnMe.read("book tickets jan 3", today).dueDay)
        assertEquals(OnMe.epochDay(2027, 1, 10), OnMe.read("submit form 10/1", today).dueDay)
        assertNull(OnMe.read("fix the tap", today).dueDay)
        assertEquals("Fix the tap", OnMe.read("fix the tap", today).what)
    }

    private fun item(dueDay: Long?, dueMinute: Int? = null, created: Long = at(today, 8 * 60)) =
        OnMeItem(id = 1, what = "Form", dueDay = dueDay, dueMinute = dueMinute, createdAtMillis = created)

    @Test
    fun remindersComeAsASequence() {
        var it = item(today + 1)
        val seen = mutableListOf<Long>()
        repeat(6) { _ ->
            val next = OnMe.nextNudge(it, at) ?: return@repeat
            seen += next
            it = it.copy(nudgedAtMillis = next)
        }
        assertEquals(
            listOf(at(today, 21 * 60), at(today + 1, 9 * 60), at(today + 1, 18 * 60), at(today + 2, 9 * 60), at(today + 4, 9 * 60)),
            seen,
        )
    }

    @Test
    fun aSetTimeGetsAnHourBefore() {
        val i = item(today + 1, 15 * 60).copy(nudgedAtMillis = at(today + 1, 9 * 60))
        assertEquals(at(today + 1, 14 * 60), OnMe.nextNudge(i, at))
        // Due early: no separate morning one.
        val early = item(today + 1, 9 * 60 + 30).copy(nudgedAtMillis = at(today, 21 * 60))
        assertEquals(at(today + 1, 8 * 60 + 30), OnMe.nextNudge(early, at))
    }

    @Test
    fun snoozeNoDateAndDone() {
        val snoozed = item(today + 1).copy(nudgedAtMillis = at(today, 21 * 60), snoozedUntilMillis = at(today, 23 * 60))
        assertEquals(at(today, 23 * 60), OnMe.nextNudge(snoozed, at))
        assertEquals(at(today + 1, 9 * 60), OnMe.nextNudge(item(null), at))
        assertNull(OnMe.nextNudge(item(today).copy(state = OnMeState.DONE), at))
        val waiting = item(today).copy(state = OnMeState.WAITING, followUpDay = today + 3)
        assertEquals(at(today + 3, 10 * 60), OnMe.nextNudge(waiting, at))
        assertNull(OnMe.nextNudge(waiting.copy(nudgedAtMillis = at(today + 3, 10 * 60)), at))
    }

    @Test
    fun messages() {
        val i = item(today).copy(what = "Fill the form.", who = "Vishal")
        assertEquals("Done ✅ fill the form", OnMe.doneMessage(i))
        assertEquals("Did Ravi send the photos?", OnMe.followUpQuestion(i.copy(who = "Ravi", what = "Send the photos", way = OnMeWay.ON_THEM)))
        assertTrue(OnMe.isDueBy(i, today))
        val back = OnMe.decode(OnMe.encode(listOf(i)))
        assertEquals(listOf(i), back)
    }
}
