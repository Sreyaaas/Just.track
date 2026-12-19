package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonTest {
    private val show = WatchItemEntity(title = "Any Show", kind = WatchKind.SERIES, status = WatchStatus.STARTED, season = 2, episode = 9, seasonLengths = "8,10,12")

    @Test
    fun `plus one after the last episode goes on to the next season`() {
        val last = Watchlist.nextEpisode(show, 100)
        assertEquals(2 to 10, last.season to last.episode)
        assertTrue(Watchlist.seasonDone(last))
        val next = Watchlist.nextEpisode(last, 101)
        assertEquals(3 to 1, next.season to next.episode)
        assertEquals("S3 E1/12", Watchlist.progress(next))
        assertEquals(19 to 30, Watchlist.overall(next))
    }

    @Test
    fun `with no season length it just counts, and next season starts at nothing seen`() {
        val open = show.copy(seasonLengths = "", episode = 40)
        assertEquals(41, Watchlist.nextEpisode(open, 1).episode)
        val s = Watchlist.nextSeason(open, 1)
        assertEquals(3 to 0, s.season to s.episode)
        assertEquals("Season 3", Watchlist.progress(s))
        assertEquals("Season 2 · 10 eps", Watchlist.progress(show.copy(episode = 0)))
    }

    @Test
    fun `the last known season done is caught up, and lengths keep their places`() {
        val end = show.copy(season = 3, episode = 12)
        assertTrue(Watchlist.caughtUp(end))
        assertEquals(30 to 30, Watchlist.overall(end))
        val gap = Watchlist.withLengths(show, listOf(0, 10, 0, 0))
        assertEquals("0,10", gap.seasonLengths)
        assertEquals(listOf(0, 10), Watchlist.lengths(gap))
        assertEquals(0, Watchlist.lengthOf(gap, 1))
        assertEquals(null, Watchlist.overall(gap))
    }
}
