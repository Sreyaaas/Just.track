package com.justtrack.app.domain

import com.justtrack.app.data.local.TripEntity
import com.justtrack.app.data.local.WishlistItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptsTest {
    @Test
    fun `gaps are read, filled, and lines left empty are dropped`() {
        val text = "Cook with {Food}\n\nBudget: {Budget?}\nTone: {Tone: warm|firm}"
        assertEquals(listOf("Food", "Budget", "Tone"), Prompts.gaps(text).map { it.name })
        assertEquals(listOf("warm", "firm"), Prompts.gaps(text)[2].choices)
        assertFalse(Prompts.ready(text, mapOf("Food" to "rice")))
        assertTrue(Prompts.ready(text, mapOf("Food" to "rice", "Tone" to "warm")))
        assertEquals("Cook with rice {odd}\n\nTone: warm", Prompts.fill(text, mapOf("Food" to "rice {odd}", "Tone" to "warm")))
    }

    @Test
    fun `every template that comes with the app is whole`() {
        assertEquals(PromptLibrary.all.size, PromptLibrary.all.map { it.id }.toSet().size)
        (PromptLibrary.all + PromptLibrary.plain("why {is} it")).forEach { t ->
            val gaps = Prompts.gaps(t.text)
            assertTrue(t.id, gaps.isNotEmpty())
            val done = Prompts.fill(t.text, gaps.associate { it.name to "x" })
            assertFalse(t.id, done.contains('{') || done.contains('}') || done.contains("not decided"))
        }
    }

    @Test
    fun `your own prompt is made from plain answers, and an AI's is read back`() {
        val made = Prompts.make("reviewing my gym week.", "what I did, how I felt", "Short list")
        assertEquals(listOf("What I did", "How I felt"), Prompts.gaps(made).map { it.name })
        assertEquals("Gym review" to "Look at {Week}\nBe kind.", Prompts.parse("Sure!\n**Title:** Gym review\n**Prompt:**\n```\nLook at {Week}\nBe kind.\n```"))
        assertNull(Prompts.parse("I can't help with that"))
        assertNull(Prompts.parse(Prompts.askToWrite("a", "b", null)))
        val mine = listOf(PromptTemplate("1", "Gym", text = made))
        assertEquals(mine, Prompts.decode(Prompts.encode(mine)))
    }

    @Test
    fun `ideas come from the trip, the wishlist and saved chats, already filled in`() {
        val today = 20_000L
        val ideas = Prompts.ideas(
            today, "INR", emptyList(),
            listOf(TripEntity(name = "Himachal", startDateEpochDay = today + 9, endDateEpochDay = today + 13, membersCsv = "Asha,Ravi", budgetMinor = 2_000_000L), TripEntity(name = "Old", startDateEpochDay = today - 90)),
            listOf(WishlistItemEntity(title = "Kindle", priceMinor = 999_900L, createdAtEpochDay = today)), emptyList(),
            listOf(ChatPrompts.Kept("a", "#fitness", "", "ChatGPT"), ChatPrompts.Kept("b", "legs #fitness", "", "Claude")), emptyList(),
        )
        assertEquals(listOf("Plan Himachal", "Is it worth buying?", "Make a fitness prompt"), ideas.map { it.title })
        assertEquals("3 friends", ideas[0].fill["Who's going"])
        ideas.forEach { idea -> assertTrue(idea.title, Prompts.gaps(idea.template.text).map { it.name }.containsAll(idea.fill.keys)) }
        assertTrue(ideas.last().isNew)
        assertTrue(Prompts.ideas(today, "INR", emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()).isEmpty())
    }
}
