package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchTonightTest {
    private val long = WatchItemEntity(id = 1, title = "Oppenheimer", runtimeMinutes = 180, genres = "Drama, History", createdAtMillis = 1)
    private val funny = WatchItemEntity(id = 2, title = "Panchayat", kind = WatchKind.SERIES, status = WatchStatus.STARTED, season = 2, episode = 3, runtimeMinutes = 35, vibe = "warm, witty", createdAtMillis = 2)
    private val bare = WatchItemEntity(id = 3, title = "Something", createdAtMillis = 3)
    private val seen = WatchItemEntity(id = 4, title = "Seen", status = WatchStatus.FINISHED, runtimeMinutes = 20)
    private val all = listOf(long, funny, bare, seen)

    private fun titles(minutes: Int?, mood: WatchTonight.Mood?) = WatchTonight.picks(all, minutes, mood).map { it.item.title }

    @Test
    fun `time and mood narrow it down, and finished ones never come back`() {
        assertEquals(listOf("Panchayat"), titles(30, null))
        assertEquals(listOf("Panchayat", "Something"), titles(120, null))
        assertEquals(listOf("Panchayat", "Something"), titles(null, WatchTonight.Mood.LAUGH))
        assertEquals(listOf("Oppenheimer", "Something"), titles(null, WatchTonight.Mood.FEEL))
        assertEquals("S2 E4 next · 35 min · witty", WatchTonight.picks(all, null, WatchTonight.Mood.LAUGH).first().why)
    }

    @Test
    fun `a reel's answer becomes one title each, with its own time`() {
        val got = WatchAi.readAll("Sure!\n\n**Title:** Prisoners\nType: Movie\nYear: 2013\nLength: 153 minutes\n\n2. Title: Dark\nType: Series\nEpisodes per season: 10,8,8\n\nTitle: Prisoners\nType: Movie\n\nTitle: No details", "https://x.y/r", now = 50)
        assertEquals(listOf("Prisoners", "Dark"), got.map { it.title })
        assertEquals(153, got[0].runtimeMinutes)
        assertEquals("10,8,8", got[1].seasonLengths)
        assertEquals(2, got.map { it.createdAtMillis }.toSet().size)
        assertTrue(WatchAi.looksLikeAnswer("Title: Dark\nType: Series\nYear: 2017"))
        assertTrue(!WatchAi.looksLikeAnswer("Title: my notes\nsomething else"))
    }

    @Test
    fun `catching up stops where you did`() {
        assertTrue(WatchAi.catchUpPrompt(funny)!!.contains("season 2, episode 3"))
        assertNull(WatchAi.catchUpPrompt(long))
        assertNull(WatchAi.catchUpPrompt(WatchItemEntity(title = "New", kind = WatchKind.SERIES)))
    }
}
