package com.justtrack.app.domain

import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.data.local.WatchStatus

/** Words for recommending a film, show, book or game to a friend, in the same spirit as [PayMessages]. */
object RecommendMessages {
    enum class Tone(val label: String) { SIMPLE("Simple"), FUNNY("Funny"), FILMY("Filmy"), DRAMA("Dramatic"), HYPE("Hype"), CRITIC("Critic") }

    /** t: the title with where it's on, "Past Lives (Netflix)". v: watch, read or play. s: what you thought, "5★ from me". */
    private class Bits(val t: String, val v: String, val s: String, val done: Boolean)

    private val funny: List<(Bits) -> String> = listOf(
        { b -> "Doctor's orders: ${b.v} ${b.t}. Twice a day if symptoms persist. ${b.s} 🩺" },
        { b -> "I'm legally required to tell you about ${b.t}. Okay, not legally. Emotionally. ${b.s} 😌" },
        { b -> "If you don't ${b.v} ${b.t}, we can still be friends. Just slightly less. ${b.s} 🤝" },
        { b -> "Cancel your plans. Actually, keep them, but ${b.v} ${b.t} after. ${b.s} 📅" },
        { b -> "Weather forecast for your weekend: heavy ${b.t} with a chance of snacks. ${b.s} 🍿" },
        { b -> "My therapist says I should share more. So: ${b.t}. ${b.s} 🛋️" },
        { b -> "Breaking: local friend won't stop talking about ${b.t}. More at 9. ${b.s} 📰" },
        { b -> "Your homework: ${b.v} ${b.t}. No extensions. ${b.s} 📚" },
    )

    private val filmy: List<(Bits) -> String> = listOf(
        { b -> "Picture abhi baaki hai, mere dost: ${b.t}. ${b.s} 🎬" },
        { b -> "Slow motion. Rain. Violins. And then you finally ${b.v} ${b.t}. ${b.s} 🌧️" },
        { b -> "In a world full of average shows, one title dared to be different: ${b.t}. ${b.s} 🎥" },
        { b -> "Interval ho gaya, ab climax dekho: ${b.t}. ${b.s} 🍿" },
        { b -> "Main yahan hoon, aur ${b.t} bhi. Bas tum nahi ho. ${b.s} 🎞️" },
        { b -> "Hero ki entry: you, pressing play on ${b.t}. Crowd goes wild. ${b.s} 🕺" },
    )

    private val drama: List<(Bits) -> String> = listOf(
        { b -> "I haven't been the same since ${b.t}. Nobody understands. Please ${b.v} it so somebody does. ${b.s} 😭" },
        { b -> "Day 3 of thinking about ${b.t}. Send help. Or just ${b.v} it. ${b.s} 🕯️" },
        { b -> "If you ever loved me, you'll ${b.v} ${b.t}. No pressure. Huge pressure. ${b.s} 💔" },
        { b -> "They don't make them like ${b.t} anymore. I checked. ${b.s} 🎻" },
        { b -> "I'll be at the window, waiting for you to finish ${b.t}. ${b.s} 🪟" },
    )

    private val hype: List<(Bits) -> String> = listOf(
        { b -> "${b.t}. That's it. That's the message. ${b.s} 🔥" },
        { b -> "STOP scrolling. ${b.v.uppercase()} ${b.t}. Thank me later. ${b.s} 🚀" },
        { b -> "No skips. No spoilers. Just ${b.t}. ${b.s} 💯" },
        { b -> "Rank 1, no debate: ${b.t}. ${b.s} 🏆" },
        { b -> "Clear your weekend. ${b.t} is the plan. ${b.s} ⚡" },
    )

    private val critic: List<(Bits) -> String> = listOf(
        { b -> "Having considered the matter carefully, I find ${b.t} essential viewing. ${b.s} 🧐" },
        { b -> "A bold, assured piece of work. ${b.t}. ${b.s} Two thumbs, one recommendation. 🎩" },
        { b -> "My review of ${b.t}, in one word: yes. ${b.s} 📝" },
        { b -> "Cinema. Art. Snacks. ${b.t} has all three, if you bring the snacks. ${b.s} 🍷" },
    )

    private fun lines(tone: Tone): List<(Bits) -> String> = when (tone) {
        Tone.SIMPLE -> emptyList()
        Tone.FUNNY -> funny
        Tone.FILMY -> filmy
        Tone.DRAMA -> drama
        Tone.HYPE -> hype
        Tone.CRITIC -> critic
    }

    fun count(tone: Tone): Int = lines(tone).size.coerceAtLeast(1)

    private fun bits(item: WatchItemEntity): Bits {
        val name = Watchlist.cleanTitle(item.title)
        val where = item.whereTo.trim().ifBlank { null }?.let { " ($it)" }.orEmpty()
        val verb = when (item.kind) {
            WatchKind.BOOK -> "read"
            WatchKind.GAME -> "play"
            else -> "watch"
        }
        val said = when (item.status) {
            WatchStatus.FINISHED -> if (item.rating > 0) "${item.rating}★ from me." else "I finished it."
            WatchStatus.STARTED -> if (item.kind == WatchKind.SERIES && item.episode > 0) "I'm on S${item.season} E${item.episode}." else "I'm into it right now."
            WatchStatus.WAITING -> "It's on my list, let's ${verb} it together."
        }
        return Bits("$name$where", verb, said, item.status == WatchStatus.FINISHED)
    }

    /** The message in [tone]; [pick] chooses among that tone's lines and wraps around. The link stays on its own line. */
    fun message(item: WatchItemEntity, tone: Tone, pick: Int): String {
        val all = lines(tone)
        val body = if (all.isEmpty()) Watchlist.recommendText(item).substringBefore('\n') else all[pick.mod(all.size)](bits(item))
        return listOfNotNull(body, item.url.trim().ifBlank { null }).joinToString("\n")
    }
}
