package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus

/** Picks something from your own list for the time and the mood you have. */
object WatchTonight {
    enum class Mood(val label: String, internal val words: List<String>) {
        LAUGH("Laugh", listOf("comed", "funny", "witty", "satir", "sitcom", "light", "hilar", "silly", "quirky", "humor", "humour", "playful")),
        THRILL("Edge of my seat", listOf("thrill", "tense", "crime", "horror", "action", "suspens", "myster", "dark", "gripping", "heist", "scary", "adrenal", "intense")),
        FEEL("Feel things", listOf("drama", "roman", "emotion", "moving", "tender", "bittersweet", "heart", "melanchol", "sad", "poignant", "wistful")),
        THINK("Think", listOf("document", "sci-fi", "science", "philosoph", "biograph", "histor", "cerebral", "mind", "thought", "psycholog", "politic", "slow-burn")),
        COSY("Switch off", listOf("cosy", "cozy", "animat", "family", "comfort", "warm", "feel-good", "feelgood", "gentle", "wholesome", "slice of life", "relax", "soothing")),
    }

    /** [sure] when its length and mood are really known, not guessed. */
    data class Pick(val item: WatchItemEntity, val why: String, val sure: Boolean)

    /** Minutes one sitting takes: the film, or the next episode. Null when it's not written down. A book or game fits any time. */
    fun sitting(item: WatchItemEntity): Int? = when (item.kind) {
        WatchKind.MOVIE, WatchKind.SERIES -> item.runtimeMinutes.takeIf { it > 0 }
        else -> 0
    }

    fun lengthText(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }

    /** What fits, the surest first. Titles with nothing written about them come last instead of being hidden. */
    fun picks(items: List<WatchItemEntity>, minutes: Int?, mood: Mood?): List<Pick> = items
        .filter { it.status != WatchStatus.FINISHED && !(it.kind == WatchKind.SERIES && Watchlist.caughtUp(it)) }
        .mapNotNull { item ->
            val length = sitting(item)
            // Ten minutes over is still a yes.
            if (minutes != null && (length ?: if (item.kind == WatchKind.MOVIE) 120 else 45) > minutes + 10) return@mapNotNull null
            val about = listOf(item.vibe, item.genres).joinToString(",").split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val fits = mood?.let { m -> about.filter { a -> m.words.any { it in a.lowercase() } } }.orEmpty()
            if (mood != null && about.isNotEmpty() && fits.isEmpty()) return@mapNotNull null
            val next = when {
                item.status != WatchStatus.STARTED -> null
                item.kind == WatchKind.SERIES -> if (Watchlist.seasonDone(item)) "season ${item.season + 1} next" else "S${item.season} E${item.episode + 1} next"
                else -> Watchlist.bookOrGameProgress(item)
            }
            Pick(
                item,
                listOfNotNull(next, length?.takeIf { it > 0 }?.let(::lengthText), fits.take(2).joinToString(", ") { it.lowercase() }.ifEmpty { null }).joinToString(" · "),
                sure = (minutes == null || length != null) && (mood == null || fits.isNotEmpty()),
            )
        }
        .sortedWith(compareByDescending<Pick> { it.sure }.thenByDescending { it.item.status == WatchStatus.STARTED }.thenBy { it.item.createdAtMillis }.thenBy { it.item.id })
}
