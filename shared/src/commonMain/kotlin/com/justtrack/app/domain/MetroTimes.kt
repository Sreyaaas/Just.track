package com.justtrack.app.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * What a route costs and when the next train comes, worked out offline from the city's file: distances
 * between stations, fare slabs, first and last trains and how often they run. Estimates, not live times.
 */
object MetroTimes {
    /** Average speed between stations, stops included. */
    private const val KM_PER_MIN = 0.55
    /** Rough distance between stations when a line has no distances. */
    private const val KM_PER_STOP = 1.2
    /** Until 3 at night it still counts as the evening before. */
    private const val NIGHT_ENDS = 3 * 60

    /** Minutes since midnight of "HH:mm"; null when it isn't one. */
    fun minutesOf(time: String?): Int? {
        val parts = time?.trim()?.split(":") ?: return null
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return h * 60 + m
    }

    fun clock(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        return "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"
    }

    /** The run of [line] that has both stations, and whether going from [a] to [b] goes along it. */
    private fun segmentFor(line: MetroLine, a: String, b: String): Pair<Int, Boolean>? {
        val i = line.segments.indexOfFirst { a in it && b in it }
        if (i < 0) return null
        val seg = line.segments[i]
        return i to (seg.indexOf(b) > seg.indexOf(a))
    }

    /** Km along [line] between two of its stations; on a ring, the shorter way round. */
    fun legKm(line: MetroLine, a: String, b: String, stops: Int): Double {
        val (i, _) = segmentFor(line, a, b) ?: return stops * KM_PER_STOP
        val seg = line.segments[i]
        val km = line.km?.getOrNull(i)?.takeIf { it.size == seg.size } ?: return stops * KM_PER_STOP
        val ring = seg.last() == seg.first()
        val ia = seg.indexOf(a)
        val ib = seg.indexOf(b)
        val d = abs(km[ib] - km[ia])
        return if (ring) minOf(d, km.last() - d) else d
    }

    fun km(route: MetroRoute): Double = route.legs.sumOf { legKm(it.line, it.from, it.to, it.stops) }

    /** Minutes on the trains, changes and walks included; not the wait for the first one. */
    fun minutes(route: MetroRoute): Int {
        val riding = route.legs.sumOf { legKm(it.line, it.from, it.to, it.stops) / KM_PER_MIN }
        val changes = route.changeAt.size * Metro.MIN_PER_CHANGE
        val walking = route.walks.values.sumOf { it.minutes + Metro.MIN_PER_CHANGE }
        return (riding + changes + walking).roundToInt().coerceAtLeast(2)
    }

    /** One ticket's worth of a route: the legs on one fare system, with no walk in between. */
    data class FarePart(val table: MetroFareTable, val km: Double, val fare: Int, val cardFare: Int, val newTicket: Boolean = true)

    data class Fare(val parts: List<FarePart>) {
        val fare: Int get() = parts.sumOf { it.fare }
        val cardFare: Int get() = parts.sumOf { it.cardFare }
        /** More than one ticket: different operators, or a walk out between stations. */
        val tickets: Int get() = parts.count { it.newTicket }
    }

    /**
     * What [route] costs by the city's fare slabs; null when a leg is on a line with no fares known.
     * [sunday] uses the Sunday/holiday slabs where the city has them; [offPeak] the off-peak card discount.
     */
    fun fare(network: MetroNetwork, route: MetroRoute, sunday: Boolean = false, offPeak: Boolean = false): Fare? {
        if (route.legs.isEmpty()) return null
        data class Part(val table: MetroFareTable, val km: Double, val stops: Int, val from: String, val to: String, val newTicket: Boolean)
        val parts = mutableListOf<Part>()
        route.legs.forEachIndexed { i, leg ->
            val table = network.fareTables.firstOrNull { leg.line.id in it.lines } ?: return null
            // A leg through a split station is priced in pieces on the same ticket.
            val cuts = leg.stationIds.withIndex().filter { (j, id) -> j > 0 && j < leg.stationIds.lastIndex && id in table.splitAt }.map { it.index }
            val bounds = listOf(0) + cuts + leg.stationIds.lastIndex
            bounds.zipWithNext().forEachIndexed { k, (a, b) ->
                val km = legKm(leg.line, leg.stationIds[a], leg.stationIds[b], b - a)
                val last = parts.lastOrNull()
                when {
                    k > 0 -> parts += Part(table, km, b - a, leg.stationIds[a], leg.stationIds[b], newTicket = false)
                    last != null && last.table.id == table.id && i !in route.walks ->
                        parts[parts.lastIndex] = last.copy(km = last.km + km, stops = last.stops + (b - a), to = leg.stationIds[b])
                    else -> parts += Part(table, km, b - a, leg.stationIds[a], leg.stationIds[b], newTicket = true)
                }
            }
        }
        return Fare(parts.map { p ->
            val base = price(p.table, p.km, p.stops, p.from, p.to, sunday) ?: return null
            val off = (if (offPeak) p.table.offPeakCardDiscountPct else null) ?: p.table.cardDiscountPct ?: 0.0
            FarePart(p.table, p.km, base, (base * (1 - off / 100.0)).roundToInt(), p.newTicket)
        })
    }

    private fun price(table: MetroFareTable, km: Double, stops: Int, from: String, to: String, sunday: Boolean): Int? {
        table.pairFares.firstOrNull { (from in it.from && to in it.to) || (to in it.from && from in it.to) }?.let { return it.fare }
        if (table.basis == "stationPair") {
            val a = table.stations.indexOf(from)
            val b = table.stations.indexOf(to)
            return table.matrix?.getOrNull(a)?.getOrNull(b)
        }
        val slabs = ((if (sunday) table.sundayHolidaySlabs else null) ?: table.slabs)?.takeIf { it.isNotEmpty() } ?: return null
        if (table.basis == "flat") return slabs.first().fare
        val byStops = table.basis == "stations"
        return slabs.sortedBy { (if (byStops) it.upToStations?.toDouble() else it.upToKm) ?: Double.MAX_VALUE }
            .firstOrNull { s ->
                val limit = if (byStops) s.upToStations?.toDouble() else s.upToKm
                limit == null || (if (byStops) stops.toDouble() else km) <= limit + 0.0001
            }?.fare ?: slabs.maxOf { it.fare }
    }

    /** Whether [minute] is in the city's weekday peak hours. */
    fun isPeak(network: MetroNetwork, minute: Int, sunday: Boolean): Boolean = !sunday && network.peakHours.any { span ->
        val (a, b) = span.split("-").map { minutesOf(it) }.let { (it.getOrNull(0) ?: return@any false) to (it.getOrNull(1) ?: return@any false) }
        minute in a until b
    }

    /** How often trains run on [line] at [minute]. */
    fun everyMin(network: MetroNetwork, line: MetroLine, minute: Int, sunday: Boolean): Int =
        (if (isPeak(network, minute, sunday)) line.peakEveryMin ?: line.offPeakEveryMin else line.offPeakEveryMin ?: line.peakEveryMin) ?: 10

    sealed interface NextTrain {
        /** Trains are running: one in [inMin], then one every [everyMin]. The last leaves about [lastAt]. */
        data class Running(val inMin: Int, val everyMin: Int, val lastAt: Int?) : NextTrain
        /** Before the first train: it comes about [at]. */
        data class First(val at: Int) : NextTrain
        /** After the last train: the next first one is about [at], [today] when it's already past midnight. */
        data class Done(val at: Int?, val today: Boolean = false) : NextTrain
        data object Unknown : NextTrain
    }

    /**
     * When the next train on [leg]'s line comes to its first station, heading its way. Trains leave the end
     * of the line from the first train, every few minutes, and take a while to get here.
     * [day] is 1 (Monday) to 7 (Sunday).
     */
    fun nextTrain(network: MetroNetwork, leg: MetroLeg, minute: Int, day: Int): NextTrain {
        // Just after midnight it's still last night's service: its last trains may be on their way, or it has shut.
        if (minute in 0 until NIGHT_ENDS) {
            val night = service(network, leg, minute + 1440, if (day == 1) 7 else day - 1)
            if (night is NextTrain.Running) return night
            val first = service(network, leg, minute, day)
            return if (night is NextTrain.Done && first is NextTrain.First) NextTrain.Done(first.at, today = true) else first
        }
        return service(network, leg, minute, day)
    }

    /** [nextTrain] on [day]'s own trains, with [minute] going on past 1440 for the small hours after it. */
    private fun service(network: MetroNetwork, leg: MetroLeg, minute: Int, day: Int): NextTrain {
        val line = leg.line
        val sunday = day == 7
        val first = minutesOf(
            when (day) { 7 -> line.sundayFirstTrain ?: network.sundayFirstTrain; 1 -> line.mondayFirstTrain ?: network.mondayFirstTrain; else -> null } ?: line.firstTrain,
        ) ?: return NextTrain.Unknown
        val last = minutesOf(line.lastTrain)?.let { if (it < 4 * 60) it + 1440 else it }
        // How far this station is from where trains start, going this way.
        val (i, forward) = segmentFor(line, leg.from, leg.to) ?: return NextTrain.Unknown
        val seg = line.segments[i]
        val start = if (forward || seg.last() == seg.first()) seg.first() else seg.last()
        val offset = if (start == leg.from) 0 else (legKm(line, start, leg.from, abs(seg.indexOf(leg.from) - seg.indexOf(start))) / KM_PER_MIN).roundToInt()
        val firstHere = first + offset
        val lastHere = last?.plus(offset)
        val tomorrowFirst = minutesOf(
            when (day) { 6 -> line.sundayFirstTrain ?: network.sundayFirstTrain; 7 -> line.mondayFirstTrain ?: network.mondayFirstTrain; else -> null } ?: line.firstTrain,
        )?.plus(offset)
        return when {
            minute < firstHere -> NextTrain.First(firstHere)
            lastHere != null && minute > lastHere -> NextTrain.Done(tomorrowFirst)
            else -> {
                val every = everyMin(network, line, minute % 1440, sunday)
                val next = firstHere + ceil((minute - firstHere).toDouble() / every).toInt() * every
                NextTrain.Running((next - minute).coerceAtLeast(0), every, lastHere)
            }
        }
    }

    /**
     * Estimated trains leaving [leg]'s first station from [from] to [until] (minutes after midnight), in order.
     * Built on [nextTrain], so it follows the first and last trains and peak and off-peak gaps.
     */
    fun departures(network: MetroNetwork, leg: MetroLeg, from: Int, until: Int, day: Int): List<Int> {
        val out = mutableListOf<Int>()
        var m = maxOf(0, from)
        repeat(60) {
            if (m > until) return out
            when (val n = nextTrain(network, leg, m, day)) {
                is NextTrain.Running -> {
                    val t = m + n.inMin
                    if (t > until) return out
                    out += t
                    m = t + 1
                }
                is NextTrain.First -> if (n.at > until || n.at <= m) return out else m = n.at
                is NextTrain.Done -> if (!n.today || n.at == null || n.at > until || n.at <= m) return out else m = n.at
                NextTrain.Unknown -> return out
            }
        }
        return out
    }

    /** A planned ride: the train to take, when you get in, and the trains either side of it. */
    data class Plan(val board: Int, val arrive: Int, val earlier: List<Int>, val later: List<Int>)

    /** Leaving at [minute]: the first train from then, and the two after it. */
    fun leaveAt(network: MetroNetwork, route: MetroRoute, minute: Int, day: Int): Plan? {
        val leg = route.legs.firstOrNull() ?: return null
        val trains = departures(network, leg, minute, minute + 180, day)
        val board = trains.firstOrNull() ?: return null
        return Plan(board, board + minutes(route), emptyList(), trains.drop(1).take(2))
    }

    /** Getting in by [minute]: the last train that makes it, the two before it, and the one after (too late). */
    fun arriveBy(network: MetroNetwork, route: MetroRoute, minute: Int, day: Int): Plan? {
        val leg = route.legs.firstOrNull() ?: return null
        val ride = minutes(route)
        val latest = minute - ride
        val trains = departures(network, leg, latest - 120, latest + 30, day)
        val board = trains.lastOrNull { it <= latest } ?: return null
        val i = trains.indexOf(board)
        return Plan(board, board + ride, trains.subList(maxOf(0, i - 2), i), trains.drop(i + 1).take(1))
    }
}
