package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatGistTest {
    @Test
    fun `the gist, the topic and every todo are read`() {
        val g = ChatGist.read("Sure!\n\n**Gist:** Five days, Manali to Kaza. Budget 18,000.\nTopic: Travel.\n- Todo: Book the bus\n- Todo: Check the pass is open.\n- Todo: book the bus")!!
        assertEquals(ChatGist("Five days, Manali to Kaza. Budget 18,000.", "travel", listOf("Book the bus", "Check the pass is open")), g)
        assertNull(ChatGist.read("I can't do that."))
        assertNull(ChatGist.read(ChatGist.prompt))
    }

    @Test
    fun `my own note is kept, and nothing is added twice`() {
        val once = ChatGist("Go in June.", "travel").into("Ask Meera")
        assertEquals("Go in June. #travel\n\nAsk Meera", once)
        assertEquals(once, ChatGist("Go in June.", "travel").into(once))
    }

    @Test
    fun `topics come from hashtags, not from links or numbers`() =
        assertEquals(listOf("travel", "घर"), ChatGist.topicsIn("#Travel and #घर, see https://x.com/a#part, item #1"))
}
