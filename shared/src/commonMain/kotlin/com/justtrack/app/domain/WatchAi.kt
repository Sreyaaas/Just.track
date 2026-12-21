package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind

/**
 * Ask an AI about a film, show, book or game by name, and read its answer back into the watchlist.
 * The prompt asks for plain "Key: value" lines, so any AI app's answer can be pasted and read here.
 */
object WatchAi {
    fun prompt(name: String, kind: WatchKind?, country: String = "India"): String {
        val what = when (kind) {
            WatchKind.MOVIE -> "the film"; WatchKind.SERIES -> "the TV series"; WatchKind.BOOK -> "the book"; WatchKind.GAME -> "the video game"; null -> "the film, series, book or game"
        }
        return """
Tell me about $what "${name.trim()}". Reply with ONLY these lines, exactly in this form, one per line, nothing before or after. Leave a value empty if you're not sure. No spoilers.
Title: 
Type: Movie, Series, Book or Game
Year: 
Creator: director, showrunner, author or studio
Genres: up to 3, comma-separated
Length: minutes for a film or an episode, pages for a book, hours to finish for a game
Episodes per season: for a series, comma-separated, e.g. 10,8,9
Language: 
Cast: up to 5 leads, comma-separated (narrator for an audiobook)
Where: where to watch, read or play it in $country, e.g. Netflix, Prime Video, Kindle, Steam
Synopsis: 2 sentences, no spoilers
Scores: e.g. IMDb 8.4 · Rotten Tomatoes 96% · Goodreads 4.2 · Metacritic 90
Age rating: 
Vibe: 3 to 5 mood words, comma-separated
If you liked: 3 similar titles, comma-separated
Awards: the biggest wins, short
Trivia: one surprising fact, one sentence
""".trim()
    }

    /** The answer's lines by key, lower-cased; markdown bold and bullets dropped. */
    fun read(answer: String): Map<String, String> = answer.lines().mapNotNull { raw ->
        val line = raw.trim().trimStart('-', '*', '•', ' ').replace("**", "").replace("__", "")
        val colon = line.indexOf(':')
        if (colon <= 0 || colon > 24) return@mapNotNull null
        val key = line.substring(0, colon).trim().lowercase()
        val value = line.substring(colon + 1).trim().trim('"').takeUnless { it.isBlank() || it.equals("n/a", true) || it == "-" || it.equals("unknown", true) }
        value?.let { key to it }
    }.toMap()

    /** [item] with whatever the answer says filled in. Fields you already typed are kept. */
    fun apply(item: WatchItemEntity, answer: String): WatchItemEntity? {
        val m = read(answer)
        if (m.size < 3) return null
        fun s(vararg k: String) = k.firstNotNullOfOrNull { m[it] }.orEmpty()
        val kind = when (s("type").lowercase().substringBefore(' ').substringBefore(',')) {
            "movie", "film" -> WatchKind.MOVIE; "series", "tv", "show" -> WatchKind.SERIES; "book", "novel", "audiobook" -> WatchKind.BOOK; "game", "video" -> WatchKind.GAME
            else -> item.kind
        }
        val length = Regex("\\d+").find(s("length").replace(",", ""))?.value?.toIntOrNull() ?: 0
        val seasons = s("episodes per season").split(',', '/', ' ').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..999 }
        var out = item.copy(
            title = item.title.ifBlank { s("title") },
            kind = kind,
            year = Regex("(1[89]|20)\\d\\d").find(s("year"))?.value?.toIntOrNull() ?: item.year,
            creator = item.creator.ifBlank { s("creator", "director", "author", "studio").take(80) },
            genres = s("genres", "genre").take(80).ifBlank { item.genres },
            language = s("language").take(40).ifBlank { item.language },
            castNames = s("cast", "starring").take(200).ifBlank { item.castNames },
            whereTo = item.whereTo.ifBlank { s("where", "where to watch").substringBefore(',').trim().take(40) },
            synopsis = s("synopsis", "plot").take(600).ifBlank { item.synopsis },
            scores = s("scores", "ratings").take(120).ifBlank { item.scores },
            ageRating = s("age rating", "rated").take(30).ifBlank { item.ageRating },
            vibe = s("vibe", "mood").take(80).ifBlank { item.vibe },
            similar = s("if you liked", "similar").take(160).ifBlank { item.similar },
            awards = s("awards").take(160).ifBlank { item.awards },
            trivia = s("trivia", "fun fact").take(300).ifBlank { item.trivia },
        )
        if (length > 0) out = when (kind) {
            WatchKind.MOVIE, WatchKind.SERIES -> out.copy(runtimeMinutes = length.coerceAtMost(999))
            WatchKind.BOOK, WatchKind.GAME -> if (out.progressTotal == 0) out.copy(progressTotal = length.coerceAtMost(99_999)) else out
        }
        if (kind == WatchKind.SERIES && seasons.isNotEmpty() && Watchlist.lengths(out).all { it == 0 }) out = Watchlist.withLengths(out, seasons)
        return out
    }
}
