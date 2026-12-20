package com.justtrack.app.domain

/** The stations a metro note names: "metro to seetharampalya", "majestic to mg road", "from indiranagar". */
object MetroNote {
    data class Stops(val fromId: String? = null, val toId: String? = null)

    /** Words that say it's a metro ride, not where it went. */
    private val filler = setOf("metro", "namma", "ride", "rides", "trip", "card", "token", "ticket", "bmrcl", "dmrc", "mmrda", "mmrc", "station", "stn", "line")

    fun read(note: String, network: MetroNetwork): Stops {
        val text = note.lowercase().replace(Regex("""[₹$]?\d+([.,]\d+)?"""), " ")
            .replace(Regex("""\s*(→|->|=>|>|–|—|\s-\s)\s*"""), " to ")
        val words = text.split(Regex("""[^\p{L}\p{N}.]+""")).filter { it.isNotEmpty() && it !in filler }
        val toAt = words.indexOf("to")
        val fromAt = words.indexOf("from")
        fun find(part: List<String>): String? = part.filter { it != "to" && it != "from" }
            .takeIf { it.isNotEmpty() }?.let { network.findStation(it.joinToString(" "))?.id }
        return when {
            toAt >= 0 -> {
                val before = if (fromAt in 0 until toAt) words.subList(fromAt + 1, toAt) else words.subList(0, toAt)
                val after = if (fromAt > toAt) words.subList(toAt + 1, fromAt) else words.subList(toAt + 1, words.size)
                val fromPart = if (fromAt > toAt) words.subList(fromAt + 1, words.size) else before
                Stops(find(fromPart), find(after)).let { if (it.fromId == it.toId) Stops(toId = it.toId) else it }
            }
            fromAt >= 0 -> Stops(fromId = find(words.subList(fromAt + 1, words.size)))
            else -> Stops()
        }
    }

    private val label = Regex("""^metro\s*·\s*[^·]*?→[^·]*?(\s*·\s*|$)""", RegexOption.IGNORE_CASE)

    /**
     * The note a ride is saved with once From and To are known: "Metro · Indiranagar → MG Road", so the
     * route reads the same everywhere, like in the ledger and in a month's notes. A note that only said where
     * ("metro", "metro to mg road", an older "Metro · A → B") is replaced; anything else the person wrote
     * stays after it: "Metro · A → B · with Ravi".
     */
    fun rideNote(note: String, fromName: String, toName: String, network: MetroNetwork): String {
        val head = "Metro · $fromName → $toName"
        val rest = note.trim().replace(label, "").trim().trimStart('·', '-', ',', ' ').trim()
        if (rest.isEmpty()) return head
        val text = rest.lowercase().replace(Regex("""[₹$]?\d+([.,]\d+)?"""), " ")
        val words = text.split(Regex("""[^\p{L}\p{N}.]+""")).filter { it.isNotEmpty() && it !in filler && it != "to" && it != "from" }
        if (words.isEmpty()) return head
        val read = read(rest, network)
        if (read.fromId != null || read.toId != null) return head
        if (network.findStation(words.joinToString(" ")) != null) return head
        return "$head · $rest"
    }
}

/**
 * What your own metro rides say, worked out from them each time and never stored: the routes you ride,
 * which way you usually go at this time of day, and what a route usually costs.
 */
object MetroHabits {
    /** One ride you logged. [hour] is when it was saved, 0–23. */
    data class Ride(val from: String, val to: String, val epochDay: Long, val hour: Int, val amountMinor: Long)

    data class Route(val from: String, val to: String, val rides: Int)

    /** Mornings, afternoons and evenings: the same route tends to go one way in each. */
    private fun part(hour: Int) = when (hour) { in 4..11 -> 0; in 12..16 -> 1; else -> 2 }

    /**
     * Up to [limit] routes to offer, best first. A route and its way back count as one, ranked by how
     * often and how lately you rode them; each comes the way you usually take it around [hour], or back
     * the other way if you've already gone out on it [today].
     */
    fun routes(rides: List<Ride>, today: Long, hour: Int, limit: Int = 3): List<Route> {
        val usable = rides.filter { it.from != it.to }
        if (usable.isEmpty()) return emptyList()
        val pairs = usable.groupBy { setOf(it.from, it.to) }
        return pairs.values.map { trips ->
            val score = trips.sumOf { r -> 1.0 / (1 + (today - r.epochDay).coerceAtLeast(0) / 30.0) }
            val lastToday = trips.filter { it.epochDay == today }.maxByOrNull { it.hour }
            val way = when {
                lastToday != null -> lastToday.to to lastToday.from
                else -> trips.filter { part(it.hour) == part(hour) }.ifEmpty { trips }
                    .groupBy { it.from to it.to }.maxBy { (_, v) -> v.size * 1000 + v.maxOf { it.epochDay } }.key
            }
            Triple(Route(way.first, way.second, trips.size), score, trips.maxOf { it.epochDay })
        }.sortedWith(compareByDescending<Triple<Route, Double, Long>> { it.second }.thenByDescending { it.third })
            .take(limit).map { it.first }
    }

    /** The station you usually start from around [hour], or overall; null with no rides. */
    fun usualStart(rides: List<Ride>, hour: Int): String? =
        (rides.filter { part(it.hour) == part(hour) }.ifEmpty { rides })
            .groupingBy { it.from }.eachCount().maxByOrNull { it.value }?.key

    /** What a ride between these two stations usually cost, either way: the most common of the last ten. */
    fun usualFare(rides: List<Ride>, from: String, to: String): Long? =
        rides.filter { setOf(it.from, it.to) == setOf(from, to) && it.amountMinor > 0 }
            .sortedByDescending { it.epochDay }.take(10)
            .groupingBy { it.amountMinor }.eachCount()
            .maxWithOrNull(compareBy<Map.Entry<Long, Int>> { it.value }.thenBy { it.key })?.key

    /** Stations you've used, most used first. */
    fun recentStations(rides: List<Ride>): List<String> =
        rides.flatMap { listOf(it.from, it.to) }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }.map { it.key }
}
