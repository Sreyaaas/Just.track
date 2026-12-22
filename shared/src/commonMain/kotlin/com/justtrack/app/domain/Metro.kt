package com.justtrack.app.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A city's metro as it runs, bundled with the app (no internet): its lines in order, the stations and
 * which lines meet where. A station on two lines is listed once and appears in both lines, which is how
 * the changes are found.
 */
@Serializable
data class MetroNetwork(
    val city: String,
    val name: String,
    val operator: String = "",
    /** When the stations and timings were last checked, as yyyy-mm-dd. */
    val asOf: String = "",
    val sources: List<String> = emptyList(),
    val lines: List<MetroLine>,
    /** Separate stations a short walk apart, like a skywalk between two lines. */
    val walks: List<MetroWalk> = emptyList(),
    val stations: List<MetroStation>,
    /** Fares by distance; a line in none of them has no fare shown. */
    val fareTables: List<MetroFareTable> = emptyList(),
    /** "HH:mm-HH:mm" on weekdays, when trains run at their peak frequency. */
    val peakHours: List<String> = emptyList(),
    val sundayFirstTrain: String? = null,
    val mondayFirstTrain: String? = null,
    /** How to ride: paying, cards, rules, changing lines. */
    val guide: List<MetroTip> = emptyList(),
) {
    private val byId: Map<String, MetroStation> by lazy { stations.associateBy { it.id } }

    /** Every spelling of each station, as typed text is compared with it. */
    private val spellings: Map<String, List<String>> by lazy {
        stations.associate { s -> s.id to (listOf(s.name) + s.aka).map(Metro::squash).filter { it.isNotEmpty() } }
    }

    fun station(id: String): MetroStation? = byId[id]

    /** The lines that stop at [stationId], in the order the city lists them. */
    fun linesAt(stationId: String): List<MetroLine> = lines.filter { line -> line.segments.any { stationId in it } }

    /** A station where two or more lines meet. */
    fun isInterchange(stationId: String): Boolean = linesAt(stationId).size > 1

    /** The station [text] names, by its name or another spelling people use. Null when nothing fits well. */
    fun findStation(text: String): MetroStation? {
        val wanted = Metro.squash(text)
        if (wanted.length < 3) return null
        fun names(s: MetroStation) = spellings[s.id].orEmpty()
        stations.firstOrNull { s -> names(s).any { it == wanted } }?.let { return it }
        // "seetharam" for Seetharampalya, "mg road metro" for MG Road: the shortest name that starts with, or is in, what was typed.
        val starts = stations.mapNotNull { s -> names(s).filter { it.startsWith(wanted) }.minOfOrNull { it.length }?.let { s to it } }
        if (wanted.length >= 4) starts.minByOrNull { it.second }?.let { return it.first }
        stations.mapNotNull { s -> names(s).filter { it.length >= 4 && wanted.startsWith(it) }.maxOfOrNull { it.length }?.let { s to it } }
            .maxByOrNull { it.second }?.first?.let { return it }
        // Spelt the way it sounds ("singanallapalli", "whitefeild"): the closest name that starts the same.
        if (wanted.length < 5) return null
        return stations.mapNotNull { s ->
            names(s).filter { it.take(3) == wanted.take(3) }.maxOfOrNull { Metro.likeness(wanted, it) }?.let { s to it }
        }.filter { it.second >= 0.6 }.maxByOrNull { it.second }?.first
    }

    /** Stations whose name or other spelling has [query] in it, best first; all of them when it's blank. */
    fun search(query: String): List<MetroStation> {
        val q = Metro.squash(query)
        if (q.isEmpty()) return stations.sortedBy { it.name.lowercase() }
        return stations.mapNotNull { s ->
            val names = spellings[s.id].orEmpty()
            when {
                names.any { it == q } -> s to 0
                names.any { it.startsWith(q) } -> s to 1
                names.any { q in it } -> s to 2
                else -> null
            }
        }.sortedWith(compareBy({ it.second }, { it.first.name.lowercase() })).map { it.first }
    }

    /**
     * The quickest way from [fromId] to [toId]: legs on one line each, with a change wherever the line
     * changes. Null when either station isn't in this city or there's no way between them.
     */
    fun route(fromId: String, toId: String): MetroRoute? {
        if (station(fromId) == null || station(toId) == null) return null
        if (fromId == toId) return null
        // Each node is a station on one line; riding a stop costs a stop, changing lines costs more.
        data class Node(val station: String, val line: String)
        val next = HashMap<Node, MutableList<Pair<Node, Int>>>()
        fun link(a: Node, b: Node, cost: Int) { next.getOrPut(a) { mutableListOf() } += b to cost }
        for (line in lines) for (segment in line.segments) for ((a, b) in segment.zipWithNext()) {
            link(Node(a, line.id), Node(b, line.id), Metro.MIN_PER_STOP)
            link(Node(b, line.id), Node(a, line.id), Metro.MIN_PER_STOP)
        }
        val nodesAt = next.keys.groupBy { it.station }
        for ((_, here) in nodesAt) for (a in here) for (b in here) if (a != b) link(a, b, Metro.MIN_PER_CHANGE)
        for (w in walks) for (a in nodesAt[w.from].orEmpty()) for (b in nodesAt[w.to].orEmpty()) {
            link(a, b, w.minutes + Metro.MIN_PER_CHANGE); link(b, a, w.minutes + Metro.MIN_PER_CHANGE)
        }

        val starts = nodesAt[fromId].orEmpty()
        if (starts.isEmpty()) return null
        val best = HashMap<Node, Int>()
        val back = HashMap<Node, Node>()
        val open = ArrayList<Node>()
        starts.forEach { best[it] = 0; open += it }
        var end: Node? = null
        while (open.isNotEmpty()) {
            val node = open.minBy { best.getValue(it) }
            open.remove(node)
            if (node.station == toId) { end = node; break }
            for ((to, cost) in next[node].orEmpty()) {
                val d = best.getValue(node) + cost
                if (d < (best[to] ?: Int.MAX_VALUE)) {
                    best[to] = d; back[to] = node
                    if (to !in open) open += to
                }
            }
        }
        val last = end ?: return null
        val path = generateSequence(last) { back[it] }.toList().reversed()
        // Each leg is a run on one line. Between two legs is a change at one station, or a walk to another.
        val legs = mutableListOf<MetroLeg>()
        val walked = mutableMapOf<Int, MetroWalk>()
        var stops = mutableListOf(path.first().station)
        fun close(lineId: String) { if (stops.size > 1) legs += MetroLeg(lines.first { it.id == lineId }, stops) }
        for ((prev, node) in path.zipWithNext()) {
            when {
                node.station != prev.station && node.line != prev.line -> {
                    close(prev.line)
                    walks.firstOrNull { setOf(it.from, it.to) == setOf(prev.station, node.station) }
                        ?.let { walked[legs.size] = MetroWalk(prev.station, node.station, it.minutes) }
                    stops = mutableListOf(node.station)
                }
                node.line != prev.line -> { close(prev.line); stops = mutableListOf(node.station) }
                else -> stops += node.station
            }
        }
        close(path.last().line)
        return MetroRoute(legs, walked, best.getValue(last))
    }
}

@Serializable
data class MetroLine(
    val id: String,
    val name: String,
    /** "#RRGGBB" */
    val color: String,
    /** "open" or "partly_open". */
    val status: String = "open",
    /** "HH:mm", from the ends of the line on a weekday; null when not known. */
    val firstTrain: String? = null,
    val lastTrain: String? = null,
    val peakEveryMin: Int? = null,
    val offPeakEveryMin: Int? = null,
    /** Stations in order, end to end. A branch is one more run that starts where it leaves the line. */
    val segments: List<List<String>>,
    val note: String? = null,
    /** First trains on Sundays and Mondays when this line differs from the rest of the city. */
    val sundayFirstTrain: String? = null,
    val mondayFirstTrain: String? = null,
    /** Each station's distance along its segment, in km from the segment's first station. */
    val km: List<List<Double>>? = null,
) {
    val stationIds: List<String> get() = segments.flatten().distinct()
    val isPartlyOpen: Boolean get() = status == "partly_open"
}

@Serializable
data class MetroStation(
    val id: String,
    val name: String,
    /** Other names people type: old names, short forms, other spellings. */
    val aka: List<String> = emptyList(),
    /** The gates out, where known (unofficial, from OpenStreetMap). */
    val exits: List<MetroExit> = emptyList(),
)

/** Gate [gate] of a station, out towards [towards]; [lift] when it has a lift or step-free way. */
@Serializable
data class MetroExit(val gate: String, val towards: String? = null, val lift: Boolean = false)

@Serializable
data class MetroFareTable(
    val id: String,
    val lines: List<String>,
    /** "distance" (km slabs), "stations" (slabs by stops), "flat", or "stationPair" ([matrix] by [stations]). */
    val basis: String = "distance",
    val slabs: List<MetroFareSlab>? = null,
    val sundayHolidaySlabs: List<MetroFareSlab>? = null,
    val cardDiscountPct: Double? = null,
    val offPeakCardDiscountPct: Double? = null,
    val note: String? = null,
    /** Stations where the fare starts again on one ticket: each side is priced by its own distance and added. */
    val splitAt: List<String> = emptyList(),
    val stations: List<String> = emptyList(),
    val matrix: List<List<Int>>? = null,
    /** Fares between particular groups of stations, either way, instead of the slabs. */
    val pairFares: List<MetroPairFare> = emptyList(),
)

/** Up to [upToKm] or [upToStations] stops (null: any further) costs [fare] rupees. */
@Serializable
data class MetroFareSlab(val upToKm: Double? = null, val upToStations: Int? = null, val fare: Int)

@Serializable
data class MetroPairFare(val from: List<String>, val to: List<String>, val fare: Int)

@Serializable
data class MetroTip(
    val title: String,
    val text: String,
    /** The one thing to remember, shown before the rest is opened. */
    val quick: String? = null,
)

@Serializable
data class MetroWalk(val from: String, val to: String, val minutes: Int)

/** A ride on one line, from its first station to its last. */
data class MetroLeg(val line: MetroLine, val stationIds: List<String>) {
    val stops: Int get() = stationIds.size - 1
    val from: String get() = stationIds.first()
    val to: String get() = stationIds.last()
}

data class MetroRoute(
    val legs: List<MetroLeg>,
    /** A walk to another station before leg [key]; [legs].size for one at the very end. */
    val walks: Map<Int, MetroWalk> = emptyMap(),
    /** A rough time, walking and changing included, without waiting for the first train. */
    val minutes: Int = legs.sumOf { it.stops } * Metro.MIN_PER_STOP + (legs.size - 1).coerceAtLeast(0) * Metro.MIN_PER_CHANGE,
) {
    val stops: Int get() = legs.sumOf { it.stops }
    val changes: Int get() = (legs.size - 1).coerceAtLeast(0)
    /** Stations where you change trains without walking to another station, in order. */
    val changeAt: List<String> get() = legs.dropLast(1).mapIndexedNotNull { i, leg -> leg.to.takeIf { (i + 1) !in walks } }
}

object Metro {
    const val MIN_PER_STOP = 2
    const val MIN_PER_CHANGE = 6

    /** The cities in the app, in the order they're offered. */
    val CITIES: List<String> = listOf("bengaluru", "mumbai", "delhi")

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): MetroNetwork = json.decodeFromString(MetroNetwork.serializer(), text)

    /** A station as an entry keeps it: "bengaluru:mg-road", so it's clear which city it's in. */
    fun stopKey(city: String, stationId: String): String = "$city:$stationId"

    /** The city and station of a [stopKey]; null when it isn't one. */
    fun splitStop(key: String?): Pair<String, String>? {
        val k = key?.trim().orEmpty()
        val at = k.indexOf(':')
        if (at <= 0 || at == k.length - 1) return null
        return k.substring(0, at) to k.substring(at + 1)
    }

    /** The city a metro card is for, from its design; null for one the app has no map of. */
    fun cityFor(design: MetroDesign?): String? = when (design) {
        MetroDesign.NAMMA -> "bengaluru"
        MetroDesign.MUMBAI -> "mumbai"
        MetroDesign.DELHI -> "delhi"
        else -> null
    }

    /** 1 for the same word, less the more letters differ (edit distance over the longer length). */
    internal fun likeness(a: String, b: String): Double {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return 1.0 - prev[b.length].toDouble() / maxOf(a.length, b.length, 1)
    }

    /** Lower case letters and digits only, so "M.G. Road" and "mg road" are the same. */
    internal fun squash(text: String): String = text.lowercase().filter { it.isLetterOrDigit() }
}
