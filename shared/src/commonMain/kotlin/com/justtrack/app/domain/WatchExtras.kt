package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchKind

/**
 * The things worth knowing that differ by kind: a film has a scene after the credits, a series an episode where it
 * gets good, a book a place in its series. They're kept as "Label: text" lines in a title's fun fact field, so
 * nothing saved before has to change and a backup carries them.
 */
object WatchExtras {
    const val HOOK = "Hook"
    const val FUN = "Fun fact"
    const val FOR_YOU = "For you"
    const val MAX = 1_500

    data class Fact(val label: String, val text: String)

    /** Each label with how to ask for it. */
    fun asked(kind: WatchKind): List<Pair<String, String>> = when (kind) {
        WatchKind.MOVIE -> listOf(
            "Best watched" to "alone, with a partner, with friends or with parents, and when",
            "Skip if" to "who won't enjoy it",
            "With family" to "is it awkward with parents or kids in the room, and why",
            "After credits" to "yes or no, is there a scene worth staying for",
            "Listen for" to "the best song or the score",
        )
        WatchKind.SERIES -> listOf(
            "Gets good at" to "the season and episode where it hooks people",
            "Status" to "ended, cancelled, or when the next season is due",
            "Skip if" to "who won't enjoy it",
            "With family" to "is it awkward with parents or kids in the room, and why",
            "Binge or sip" to "how many episodes a night suits it",
        )
        WatchKind.BOOK -> listOf(
            "Series order" to "e.g. book 2 of 5, or stands alone",
            "Reads like" to "easy, medium or dense, and why",
            "Give it" to "how many pages before deciding to stop",
            "Skip if" to "who won't enjoy it",
            "On screen" to "its film or series, and which to do first",
        )
        WatchKind.GAME -> listOf(
            "Difficulty" to "easy to brutal, and whether it can be changed",
            "Play with" to "solo, co-op or online",
            "One sitting" to "how long a good session is",
            "Know first" to "one tip the game never tells you",
            "Skip if" to "who won't enjoy it",
        )
    }

    private val known = (listOf(HOOK, FOR_YOU, FUN) + WatchKind.entries.flatMap { k -> asked(k).map { it.first } }).associateBy { it.lowercase() }

    /** A line with no label we know is a fun fact, as every one saved before was. */
    fun read(text: String): List<Fact> = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
        val label = known[line.substringBefore(':', "").trim().lowercase()]
        if (label == null) Fact(FUN, line) else Fact(label, line.substringAfter(':').trim())
    }.filter { it.text.isNotEmpty() }

    private fun write(facts: List<Fact>): String {
        val out = StringBuilder()
        // Whole lines only: a fact cut in half reads as nonsense.
        facts.forEach { f ->
            val line = "${f.label}: ${f.text}"
            if (out.length + line.length + 1 <= MAX) {
                if (out.isNotEmpty()) out.append('\n')
                out.append(line)
            }
        }
        return out.toString()
    }

    /** [old] with what the answer says: a new answer replaces the same label, and the rest stays. */
    internal fun fill(old: String, kind: WatchKind, answer: Map<String, String>): String {
        val labels = listOf(HOOK, FOR_YOU) + asked(kind).map { it.first } + FUN
        val got = labels.mapNotNull { l ->
            (answer[l.lowercase()] ?: if (l == FUN) answer["trivia"] else null)?.trim()?.take(300)?.ifBlank { null }?.let { Fact(l, it) }
        }
        if (got.isEmpty()) return old
        val kept = read(old).filter { o -> got.none { it.label == o.label } }
        return write((got + kept).sortedBy { f -> labels.indexOf(f.label).let { if (it < 0) labels.size else it } })
    }

    /** [share] is how full it is, 0..1, when the scale is known. */
    data class Score(val from: String, val value: String, val share: Float?)

    private val number = Regex("""(\d+(?:\.\d+)?)\s*(%|/\s*\d+)?\s*$""")

    fun scores(text: String): List<Score> = text.split('·', '|', ';', ',').map { it.trim() }.filter { it.isNotEmpty() }.map { s ->
        val m = number.find(s) ?: return@map Score("", s, null)
        val from = s.removeRange(m.range).trim().trimEnd(':', '-').trim()
        val n = m.groupValues[1].toFloat()
        val unit = m.groupValues[2]
        val name = from.lowercase()
        val of = when {
            unit == "%" -> 100f
            unit.startsWith("/") -> unit.drop(1).trim().toFloatOrNull() ?: 0f
            "goodreads" in name || "letterboxd" in name -> 5f
            n <= 10f && "metacritic" !in name -> 10f
            else -> 100f
        }
        Score(from, m.groupValues[1] + if (unit == "%") "%" else "", if (of <= 0f) null else (n / of).coerceIn(0f, 1f))
    }
}
