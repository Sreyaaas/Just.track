package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnMeAgainTest {
    private val today = OnMe.epochDay(2026, 12, 22) // a Tuesday
    private fun item(every: OnMeEvery?, due: Long?, monthDay: Int? = null) =
        OnMeItem(id = 1, what = "Pay the maid", every = every, dueDay = due, monthDay = monthDay, createdAtMillis = 0, steps = listOf(OnMeStep("Cash", done = true)))

    private fun next(item: OnMeItem, on: Long = today) = OnMe.nextTime(item, on, 2, 5)!!

    @Test
    fun `the next one lands after today however late this one was`() {
        assertNull(OnMe.nextTime(item(null, today), today, 2, 5))
        assertEquals(today + 1, next(item(OnMeEvery.DAY, today - 9)).dueDay)
        assertEquals(today + 7, next(item(OnMeEvery.WEEK, today)).dueDay)
        assertEquals(today + 5, next(item(OnMeEvery.WEEK, today - 16)).dueDay)
        // Done early: the one after it, not the same one again.
        assertEquals(today + 10, next(item(OnMeEvery.WEEK, today + 3)).dueDay)
        assertEquals(OnMe.epochDay(2027, 12, 22), next(item(OnMeEvery.YEAR, today)).dueDay)
        assertEquals(false, next(item(OnMeEvery.DAY, today)).steps.single().done)
    }

    @Test
    fun `the 31st comes back after a short month`() {
        val jan = OnMe.epochDay(2027, 1, 31)
        val feb = next(item(OnMeEvery.MONTH, jan), jan)
        assertEquals(OnMe.epochDay(2027, 2, 28), feb.dueDay)
        assertEquals(OnMe.epochDay(2027, 3, 31), next(feb, feb.dueDay!!).dueDay)
    }

    @Test
    fun `typed repeats are understood`() {
        val maid = OnMe.read("Pay the maid every month on the 1st", today)
        assertEquals(OnMeEvery.MONTH, maid.every)
        assertEquals(OnMe.epochDay(2027, 1, 1), maid.dueDay)
        assertEquals("Pay the maid", maid.what)
        val call = OnMe.read("Call amma every sunday 7pm", today)
        assertEquals(OnMeEvery.WEEK, call.every)
        assertEquals(today + 5, call.dueDay)
        assertEquals(19 * 60, call.dueMinute)
        assertEquals("Call amma", call.what)
        val pill = OnMe.read("take the tablet every day", today)
        assertEquals(OnMeEvery.DAY to today, pill.every to pill.dueDay)
        assertNull(OnMe.read("send everything to Ravi tomorrow", today).every)
    }

    @Test
    fun `a day plan and steps come back from an AI`() {
        val items = listOf(item(null, today), item(null, today).copy(id = 7, what = "Send form"))
        val slots = OnMeAi.readPlan("**Number:** 2\nAt: 14:30\nWhy: Quick\n\nNumber: 1\nAt: 25:00\n\nNumber: 9\nAt: 10:00", items)
        assertEquals(listOf(OnMeAi.Slot(7, 14 * 60 + 30, "Quick")), slots)
        assertEquals(listOf("Find the ID", "Fill the form"), OnMeAi.readSteps("1. Step: Find the ID\n2. Step: Fill the form.").map { it.text })
    }

    @Test
    fun `older saved promises still open`() {
        assertEquals("Call", OnMe.decode("""[{"id":1,"what":"Call","createdAtMillis":5}]""").single().what)
    }

    @Test
    fun `kept counts only ones with a day`() {
        val done = listOf(item(null, 10).copy(state = OnMeState.DONE, doneAtMillis = 9), item(null, 10).copy(state = OnMeState.DONE, doneAtMillis = 11), item(null, null).copy(state = OnMeState.DONE, doneAtMillis = 1))
        assertEquals(1 to 2, OnMe.kept(done) { it })
    }
}
