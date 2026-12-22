package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.nowMillis

/**
 * Ask an AI about a film, show, book or game by name, and read its answer back into the watchlist.
 * The prompt asks for plain "Key: value" lines, so any AI app's answer can be pasted and read here.
 */
object WatchAi {
    /** The lines every kind has, then the ones only that kind does. */
    private fun form(country: String, kind: WatchKind?): String = listOfNotNull(
        "Title: ",
        "Type: Movie, Series, Book or Game",
        "Hook: one line that would make a friend start it tonight, no spoilers",
        "Year: ",
        "Creator: director, showrunner, author or studio",
        "Genres: up to 3, comma-separated",
        when (kind) {
            WatchKind.MOVIE -> "Length: minutes"
            WatchKind.SERIES -> "Length: minutes an episode"
            WatchKind.BOOK -> "Length: pages"
            WatchKind.GAME -> "Length: hours to finish the main story"
            null -> "Length: minutes for a film or an episode, pages for a book, hours to finish for a game"
        },
        "Episodes per season: for a series, comma-separated, e.g. 10,8,9".takeIf { kind == null || kind == WatchKind.SERIES },
        "Language: ",
        if (kind == WatchKind.BOOK) "Cast: the audiobook's narrator" else "Cast: up to 5 leads, comma-separated (narrator for an audiobook)",
        "Where: the one best place to get it in $country, e.g. " + when (kind) {
            WatchKind.BOOK -> "Kindle, Audible"
            WatchKind.GAME -> "Steam, PlayStation"
            WatchKind.MOVIE, WatchKind.SERIES -> "Netflix, Prime Video, JioHotstar"
            null -> "Netflix, Prime Video, Kindle, Steam"
        },
        "Synopsis: 2 sentences, no spoilers",
        "Scores: only ones you're sure of, e.g. " + when (kind) {
            WatchKind.BOOK -> "Goodreads 4.2"
            WatchKind.GAME -> "Metacritic 90 · Steam 95%"
            WatchKind.MOVIE, WatchKind.SERIES -> "IMDb 8.4 · Rotten Tomatoes 96%"
            null -> "IMDb 8.4 · Rotten Tomatoes 96% · Goodreads 4.2 · Metacritic 90"
        },
        "Age rating: ",
        "Vibe: 3 to 5 mood words, comma-separated",
        "If you liked: 3 similar titles, comma-separated",
        "Awards: the biggest wins, short",
    ).plus(kind?.let { k -> WatchExtras.asked(k).map { (label, how) -> "$label: $how" } }.orEmpty())
        .plus("Fun fact: one surprising thing, one sentence").joinToString("\n")

    /** Asks about one title. With [loved], what you've rated highly, it also says whether you'd like it. */
    fun prompt(name: String, kind: WatchKind?, country: String = "India", loved: List<String> = emptyList()): String {
        val what = when (kind) {
            WatchKind.MOVIE -> "the film"; WatchKind.SERIES -> "the TV series"; WatchKind.BOOK -> "the book"; WatchKind.GAME -> "the video game"; null -> "the film, series, book or game"
        }
        return buildString {
            append("Tell me about $what \"${name.trim()}\". Look it up if you can. Reply with ONLY these lines, exactly in this form, one per line, nothing before or after. Leave a value empty if you're not sure. Keep each short. No spoilers.\n")
            append(form(country, kind))
            if (loved.isNotEmpty()) append("\n${WatchExtras.FOR_YOU}: I loved ${loved.joinToString(", ")}. In one honest sentence, would I like this too, and why or why not?")
        }
    }

    /** Your highest rated, the same kind first, to compare a new one with. */
    fun loved(items: List<WatchItemEntity>, than: WatchItemEntity? = null, max: Int = 6): List<String> = items
        .filter { it.rating >= 4 && it.id != than?.id }
        .sortedWith(compareByDescending<WatchItemEntity> { it.kind == than?.kind }.thenByDescending { it.rating }.thenByDescending { it.finishedEpochDay ?: 0L })
        .take(max).map { it.title.trim() }

    /** "What should I watch next?", from what you've rated and without what you already have. */
    fun picksPrompt(items: List<WatchItemEntity>, kind: WatchKind, mood: String = "", country: String = "India"): String = buildString {
        fun names(list: List<WatchItemEntity>) = list.joinToString(", ") { it.title.trim() }
        val word = when (kind) { WatchKind.MOVIE -> "films"; WatchKind.SERIES -> "series"; WatchKind.BOOK -> "books"; WatchKind.GAME -> "games" }
        append("Recommend 5 $word for me. Skip the obvious ones everyone has heard of, unless one fits perfectly.\n")
        val loved = loved(items, WatchItemEntity(id = -1, title = "", kind = kind), 12)
        if (loved.isNotEmpty()) append("I loved: ").append(loved.joinToString(", ")).append('\n')
        val disliked = items.filter { it.rating in 1..2 }.take(8)
        if (disliked.isNotEmpty()) append("I didn't like: ").append(names(disliked)).append('\n')
        if (mood.isNotBlank()) append("I'm in the mood for: ").append(mood.trim().take(200)).append('\n')
        val have = items.filter { it.kind == kind }.take(80)
        if (have.isNotEmpty()) append("I already have these, so leave them out: ").append(names(have)).append('\n')
        append("\nReply with ONLY these lines for each one, in exactly this form, with an empty line between titles. Leave a value empty if you're not sure. No spoilers.\n\n")
        append(form(country, kind))
        append("\n${WatchExtras.FOR_YOU}: one honest sentence on why it suits me")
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
        return if (m.size < 3) null else fill(item, m)
    }

    private fun fill(item: WatchItemEntity, m: Map<String, String>): WatchItemEntity {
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
            trivia = WatchExtras.fill(item.trivia, kind, m),
        )
        if (length > 0) out = when (kind) {
            WatchKind.MOVIE, WatchKind.SERIES -> out.copy(runtimeMinutes = length.coerceAtMost(999))
            WatchKind.BOOK, WatchKind.GAME -> if (out.progressTotal == 0) out.copy(progressTotal = length.coerceAtMost(99_999)) else out
        }
        if (kind == WatchKind.SERIES && seasons.isNotEmpty() && Watchlist.lengths(out).all { it == 0 }) out = Watchlist.withLengths(out, seasons)
        return out
    }

    /** Everything a reel or a post names, such as "10 thrillers you missed". */
    fun reelPrompt(link: String, caption: String = "", country: String = "India"): String = buildString {
        append("Someone shared this with me and I want to save every film, series, book or game it recommends.\n")
        if (link.isNotBlank()) append("Link: ").append(link.trim()).append('\n')
        if (caption.isNotBlank()) append("What it says: ").append(caption.trim().take(2500)).append('\n')
        append("\nOpen or look up the post and list every title it shows or names, in its order. If you can't see it, don't guess: say so, and ask me for a screenshot or the caption.\n")
        append("Then reply with ONLY these lines for each title, in exactly this form, with an empty line between titles. Leave a value empty if you're not sure. No spoilers.\n\n")
        append(form(country, null))
    }

    private val KEYS = setOf("type", "year", "creator", "genres", "length", "language", "cast", "where", "synopsis", "scores", "vibe")

    fun looksLikeAnswer(text: String): Boolean = AiLines.blocks(text, "title").any { b -> b.keys.count { it in KEYS } >= 2 }

    /** The titles in an answer, ready to save, each only once. [link] is the post they came from. */
    fun readAll(answer: String, link: String = "", now: Long = nowMillis()): List<WatchItemEntity> =
        AiLines.blocks(answer, "title").filter { b -> b.keys.any { it in KEYS } }.take(60)
            // A title's own time also names its poster, so no two may share one.
            .mapIndexed { i, m -> fill(WatchItemEntity(title = Watchlist.cleanTitle(m.getValue("title")), url = link, createdAtMillis = now + i), m) }
            .distinctBy { it.title.lowercase() to it.kind }

    /** Where you've got to, as words an AI can stop at. Null when nothing's been seen yet. */
    fun upTo(item: WatchItemEntity): String? = when (item.kind) {
        WatchKind.SERIES -> when {
            item.episode > 0 -> "season ${item.season}, episode ${item.episode}"
            item.season > 1 -> "the end of season ${item.season - 1}"
            else -> null
        }
        WatchKind.BOOK -> item.progress.takeIf { it > 0 }?.let { n -> (if (Watchlist.unit(item) == "ch") "chapter $n" else "page $n") + (item.progressTotal.takeIf { it > 0 }?.let { " of $it" } ?: "") }
        WatchKind.GAME -> item.progress.takeIf { it > 0 }?.let { "about $it hours in" }
        WatchKind.MOVIE -> null
    }

    /** "Where was I?" The answer is for reading over there, and stops exactly where you did. */
    fun catchUpPrompt(item: WatchItemEntity): String? {
        val at = upTo(item) ?: return null
        val name = "\"${item.title.trim()}\"" + listOfNotNull(item.year.takeIf { it > 0 }?.toString(), item.creator.trim().ifBlank { null }).joinToString(", ").let { if (it.isEmpty()) "" else " ($it)" }
        return """
I stopped $name at $at and I've forgotten where things stand. Catch me up on everything up to and including that point.
STRICT: nothing from after it. No hints, no "this matters later", no names, deaths, twists or relationships I haven't reached. If you're not sure whether something comes later, leave it out and say you left something out.
Give me: 1) the story so far in 5 short lines, 2) who's who, one line each, as I know them at that point, 3) what was left hanging, 4) the last thing that happened.
""".trim()
    }
}
