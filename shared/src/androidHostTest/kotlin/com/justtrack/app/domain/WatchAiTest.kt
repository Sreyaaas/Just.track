package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import org.junit.Test
import org.junit.Assert.assertEquals

class WatchAiTest {
    @Test
    fun readsAnAnswerWithMarkdown() {
        val answer = """
            Sure! Here you go:
            **Title:** Past Lives
            - **Type:** Movie
            Year: 2023
            Creator: Celine Song
            Genres: Drama, Romance
            Length: 106 minutes
            Cast: Greta Lee, Teo Yoo
            Where: Prime Video, Lionsgate Play
            Scores: IMDb 7.8 · Rotten Tomatoes 95%
            Trivia: N/A
        """.trimIndent()
        val out = WatchAi.apply(WatchItemEntity(title = "", kind = WatchKind.SERIES), answer)!!
        assertEquals("Past Lives", out.title)
        assertEquals(WatchKind.MOVIE, out.kind)
        assertEquals(2023, out.year)
        assertEquals(106, out.runtimeMinutes)
        assertEquals("Prime Video", out.whereTo)
        assertEquals("", out.trivia)
    }

    @Test
    fun keepsWhatWasTypedAndFillsSeasons() {
        val out = WatchAi.apply(WatchItemEntity(title = "Dark", kind = WatchKind.SERIES, creator = "Baran bo Odar"), "Title: Dark\nType: Series\nCreator: Someone\nEpisodes per season: 10, 8, 8")!!
        assertEquals("Baran bo Odar", out.creator)
        assertEquals(listOf(10, 8, 8), Watchlist.lengths(out))
    }

    @Test
    fun `each kind asks its own things and what comes back is kept by name`() {
        val film = WatchItemEntity(id = 1, title = "Arrival", trivia = "An old fact")
        val ask = WatchAi.prompt("Arrival", WatchKind.MOVIE, loved = listOf("Dune"))
        assertEquals(true, "After credits:" in ask && "I loved Dune" in ask && "Episodes per season" !in ask && "Series order" !in ask)
        val out = WatchAi.apply(film, "Title: Arrival\nType: Movie\nHook: Talk first\nSkip if: you want battles\nFor you: yes")!!
        assertEquals(listOf("Hook" to "Talk first", "For you" to "yes", "Skip if" to "you want battles", "Fun fact" to "An old fact"), WatchExtras.read(out.trivia).map { it.label to it.text })
        // Asking again replaces, never piles up.
        assertEquals(out.trivia, WatchAi.apply(out, "Title: Arrival\nType: Movie\nHook: Talk first\nSkip if: you want battles")!!.trivia)
    }

    @Test
    fun `scores are read on their own scale`() {
        val s = WatchExtras.scores("IMDb 8.4 · Rotten Tomatoes 96% · Goodreads 4.0 · Metacritic 90 · IGN 9/10 · Loved by all")
        assertEquals(listOf(0.84f, 0.96f, 0.8f, 0.9f, 0.9f, null), s.map { it.share })
        assertEquals(listOf("IMDb", "Rotten Tomatoes", "Goodreads", "Metacritic", "IGN", ""), s.map { it.from })
    }

    @Test
    fun `picks leave out what you have, and a finished show never gets a made-up season`() {
        val dark = WatchItemEntity(id = 1, title = "Dark", kind = WatchKind.SERIES, status = com.justtrack.app.data.local.WatchStatus.STARTED, season = 3, episode = 8, seasonLengths = "10,8,8", rating = 5)
        val ask = WatchAi.picksPrompt(listOf(dark), WatchKind.SERIES, "short")
        assertEquals(true, "I loved: Dark" in ask && "leave them out: Dark" in ask && "mood for: short" in ask)
        assertEquals(3 to 8, Watchlist.nextEpisode(dark, 1).let { it.season to it.episode })
        assertEquals(1 to 0, Watchlist.again(dark, 1).let { it.season to it.episode })
        assertEquals(listOf("Netflix"), Watchlist.apps(listOf(dark.copy(whereTo = "Netflix")), emptyList()).map { it.name })
    }
}
