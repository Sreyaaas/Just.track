package com.justtrack.app.domain

import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class ChatPromptsTest {
    private fun kept(n: Int, notes: String = "note $n") = ChatPrompts.Kept("Chat $n", notes, "https://claude.ai/share/$n", "Claude")

    @Test
    fun `carrying on takes the note and the link along`() {
        val said = ChatPrompts.carryOn(kept(1))
        assertTrue("Chat 1" in said && "note 1" in said && "https://claude.ai/share/1" in said)
        assertFalse("What it came to" in ChatPrompts.carryOn(kept(1, notes = " ")))
    }

    @Test
    fun `a question over many chats stays short enough to send`() {
        val said = ChatPrompts.askAll("Which laptop did I pick?", (1..100).map { kept(it, "x".repeat(900)) })
        assertTrue(said.startsWith("Which laptop did I pick?") && "Chat 1 (Claude)" in said)
        assertTrue(said.length <= 9_000)
        assertFalse("Chat 100 (" in said)
    }
}
