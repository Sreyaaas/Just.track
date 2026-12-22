package com.justtrack.app.domain

import com.justtrack.app.data.local.PlaceEntity
import com.justtrack.app.data.local.PlaceKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What makes a saved place worth going to. Kept as JSON in the place's own row. */
@Serializable
data class PlaceFacts(
    val area: String = "",
    val address: String = "",
    /** "₹800 for two", "Free", "₹4,500 a night". */
    val cost: String = "",
    val mustTry: String = "",
    val bestTime: String = "",
    val hours: String = "",
    val vibe: String = "",
    /** Why it was worth saving, in a sentence. */
    val why: String = "",
    val tip: String = "",
    /** The day you mean to go. */
    val planDay: Long? = null,
    val archived: Boolean = false,
) {
    fun any(): Boolean = this != PlaceFacts(planDay = planDay, archived = archived)
}

private val factsJson = Json { ignoreUnknownKeys = true; encodeDefaults = false }

val PlaceEntity.about: PlaceFacts
    get() = if (facts.isBlank()) PlaceFacts() else runCatching { factsJson.decodeFromString(PlaceFacts.serializer(), facts) }.getOrDefault(PlaceFacts())

fun PlaceEntity.with(about: PlaceFacts): PlaceEntity =
    copy(facts = if (about == PlaceFacts()) "" else factsJson.encodeToString(PlaceFacts.serializer(), about))

/**
 * Turns a reel into places. The app can't open the link itself, so it asks an AI app that can, and reads
 * the answer back. One reel often holds several places, so the answer can too.
 */
object PlaceAi {
    private val FORM = """
Place: its name, exactly as it's called on Google Maps
Type: Cafe, Food, Stay, Sight, Shop or Thing to do
City: 
Area: neighbourhood
Address: 
Cost: e.g. ₹800 for two, ₹4,500 a night, Free
Must try: up to 3 things to order, see or do
Best time: when to go
Hours: opening hours
Vibe: 3 mood words, comma-separated
Why: why it's worth going, one sentence
Tip: one thing to know before going
""".trim()

    fun reelPrompt(link: String, caption: String = ""): String = buildString {
        append("Someone shared this with me and I want to save every place in it.\n")
        if (link.isNotBlank()) append("Link: ").append(link.trim()).append('\n')
        if (caption.isNotBlank()) append("What it says: ").append(caption.trim().take(2500)).append('\n')
        append("\nOpen or look up the post and find the places it shows or names. If you can't see it, don't guess: say so, and ask me for a screenshot or the caption.\n")
        append("Then reply with ONLY these lines for each place, in exactly this form, with an empty line between places. Leave a value empty if you're not sure. Check prices and hours if you can.\n\n")
        append(FORM)
        if (link.isNotBlank()) append("\nLink: ").append(link.trim())
    }

    fun namePrompt(name: String, city: String): String =
        "Tell me about \"${name.trim()}\"${if (city.isBlank()) "" else " in ${city.trim()}"}. Reply with ONLY these lines, in exactly this form. Leave a value empty if you're not sure.\n\n$FORM"

    /** A day out from what's already saved. The answer stays in the AI app, so it's free to be written for reading. */
    fun dayPrompt(city: String, places: List<PlaceEntity>): String = buildString {
        append("Plan one relaxed day in ").append(city.trim()).append(" from my saved places. Pick what fits together, keep walking and travel short, put meals at meal times, and mind opening hours. Give times, how to get between them and a rough cost. Say which ones you left out and why.\n\nMy places:\n")
        places.take(25).forEach { p ->
            val a = p.about
            append("- ").append(p.name).append(" (").append(p.kind.label)
            listOf(a.area, a.cost, a.bestTime, a.hours).filter { it.isNotBlank() }.forEach { append(", ").append(it) }
            append(")\n")
        }
    }.trim()

    fun looksLikeAnswer(text: String): Boolean = AiLines.blocks(text, "place").any { block -> block.keys.count { it in KEYS } >= 2 }

    private val KEYS = setOf("type", "city", "area", "address", "cost", "must try", "best time", "hours", "vibe", "why", "tip")

    /** The places in an answer, ready to save. [link] is the reel they came from, when the answer doesn't repeat it. */
    fun read(answer: String, link: String = ""): List<PlaceEntity> =
        AiLines.blocks(answer, "place").filter { block -> block.keys.any { it in KEYS } }.map { m ->
            fun s(key: String, max: Int = 160) = m[key].orEmpty().take(max).trim()
            PlaceEntity(
                name = s("place", 120),
                kind = kind(s("type")),
                city = s("city", 60).substringBefore(','),
                url = m["link"]?.takeIf { it.startsWith("http") } ?: link,
            ).with(
                PlaceFacts(
                    area = s("area", 80), address = s("address", 240), cost = s("cost", 60), mustTry = s("must try"), bestTime = s("best time", 100),
                    hours = s("hours", 100), vibe = s("vibe", 80), why = s("why", 300), tip = s("tip", 300),
                ),
            )
        }.distinctBy { it.name.lowercase() to it.city.lowercase() }

    /** [place] with what the answer adds. What you typed stays. */
    fun fill(place: PlaceEntity, answer: String): PlaceEntity? {
        val got = read(answer).let { all -> all.firstOrNull { it.name.equals(place.name.trim(), ignoreCase = true) } ?: all.singleOrNull() } ?: return null
        val new = got.about
        val old = place.about
        fun pick(a: String, b: String) = a.ifBlank { b }
        return place.copy(name = place.name.ifBlank { got.name }, city = place.city.ifBlank { got.city }, kind = got.kind).with(
            old.copy(
                area = pick(new.area, old.area), address = pick(new.address, old.address), cost = pick(new.cost, old.cost), mustTry = pick(new.mustTry, old.mustTry),
                bestTime = pick(new.bestTime, old.bestTime), hours = pick(new.hours, old.hours), vibe = pick(new.vibe, old.vibe), why = pick(new.why, old.why), tip = pick(new.tip, old.tip),
            ),
        )
    }

    private fun kind(text: String): PlaceKind {
        val t = text.lowercase()
        fun has(vararg words: String) = words.any { it in t }
        return when {
            has("cafe", "café", "coffee", "bakery") -> PlaceKind.CAFE
            has("food", "restaurant", "bar", "pub", "eat", "dessert", "brewery") -> PlaceKind.FOOD
            has("stay", "hotel", "resort", "hostel", "homestay", "villa") -> PlaceKind.STAY
            has("shop", "store", "market", "mall") -> PlaceKind.SHOP
            has("thing", "activity", "experience", "trek", "event") -> PlaceKind.THING
            else -> PlaceKind.SIGHT
        }
    }

    /** What to send a friend: names, where, and a line each. */
    fun shareText(title: String, places: List<PlaceEntity>): String = buildString {
        append(title.trim())
        places.forEach { p ->
            val a = p.about
            append("\n\n").append(p.name)
            listOf(a.area, p.city).filter { it.isNotBlank() }.distinct().joinToString(", ").takeIf { it.isNotEmpty() }?.let { append(" (").append(it).append(')') }
            listOf(a.why.ifBlank { p.note }, a.mustTry.takeIf { it.isNotBlank() }?.let { "Try: $it" }.orEmpty(), a.cost, p.url).filter { it.isNotBlank() }.forEach { append('\n').append(it) }
        }
    }
}
