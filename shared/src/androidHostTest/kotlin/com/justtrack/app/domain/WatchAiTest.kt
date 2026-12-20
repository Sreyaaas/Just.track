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
}
