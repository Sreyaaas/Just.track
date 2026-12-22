package com.justtrack.app.domain

/** How long a metro card's money lasts, going by how you've ridden these last four weeks. Worked out each time, never stored. */
object MetroRunway {
    data class Spend(val epochDay: Long, val amountMinor: Long)

    /** One day ahead: what it usually costs, and whether the card still covers it. */
    data class Day(val epochDay: Long, val needMinor: Long, val covered: Boolean)

    data class Runway(
        /** What a usual week costs. */
        val weekMinor: Long,
        /** Today and the six days after it. */
        val days: List<Day>,
        /** The first day the money won't cover; null when it lasts past [HORIZON] days. */
        val runsOutOn: Long?,
        /** Enough for a usual week, in the fifties that machines and apps take. */
        val topUpMinor: Long,
    )

    /** Monday is 0. */
    private fun weekday(epochDay: Long): Int = (((epochDay + 3) % 7 + 7) % 7).toInt()

    /** Null until there are three rides to go by. */
    fun of(spends: List<Spend>, balanceMinor: Long, today: Long): Runway? {
        val recent = spends.filter { it.amountMinor > 0L && it.epochDay in (today - 27)..today }
        if (recent.size < 3) return null
        val weeks = ((today - recent.minOf { it.epochDay }) / 7 + 1).coerceIn(1, 4)
        val usual = LongArray(7)
        recent.forEach { usual[weekday(it.epochDay)] += it.amountMinor }
        for (i in usual.indices) usual[i] = usual[i] / weeks
        val week = usual.sum()
        if (week <= 0L) return null
        val spentToday = recent.filter { it.epochDay == today }.sumOf { it.amountMinor }
        var left = balanceMinor
        val ahead = (0 until HORIZON).map { n ->
            val day = today + n
            val need = if (n == 0) (usual[weekday(day)] - spentToday).coerceAtLeast(0L) else usual[weekday(day)]
            left -= need
            Day(day, need, need == 0L && left + need > 0L || left >= 0L)
        }
        val short = (week - balanceMinor).takeIf { it > 0L } ?: week
        return Runway((week + 50) / 100 * 100, ahead.take(7), ahead.firstOrNull { it.needMinor > 0L && !it.covered }?.epochDay, ((short + STEP - 1) / STEP) * STEP)
    }

    const val HORIZON = 45
    private const val STEP = 50_00L
}

/** A month of rides on a card: how many, what they cost and where you were most. */
object MetroMonth {
    data class Summary(val rides: Int, val spentMinor: Long, val perDay: List<Int>, val topStop: String?)

    /** [rides] are what the card paid for; only those from [first] to [last] count. */
    fun of(rides: List<com.justtrack.app.data.local.TransactionDetailRow>, first: Long, last: Long): Summary {
        val mine = rides.filter { it.dateEpochDay in first..last && Cards.takenBy(it) > 0L }
        val counts = mine.groupingBy { it.dateEpochDay }.eachCount()
        return Summary(
            mine.size, mine.sumOf(Cards::takenBy), (first..last).map { counts[it] ?: 0 },
            mine.flatMap { listOfNotNull(it.fromStop, it.toStop) }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
        )
    }

    /** What the card's discount came to on the rides whose stations are known, going by [net]'s fares; null when none are. */
    fun savedMinor(rides: List<com.justtrack.app.data.local.TransactionDetailRow>, net: MetroNetwork, first: Long, last: Long): Long? {
        val known = rides.filter { it.dateEpochDay in first..last && Cards.takenBy(it) > 0L }.mapNotNull { ride ->
            val (city, from) = Metro.splitStop(ride.fromStop) ?: return@mapNotNull null
            val to = Metro.splitStop(ride.toStop)?.second ?: return@mapNotNull null
            if (city != net.city) return@mapNotNull null
            val route = net.route(from, to) ?: return@mapNotNull null
            MetroTimes.fare(net, route, sunday = ((ride.dateEpochDay + 3) % 7) == 6L)?.let { (it.fare - it.cardFare) * 100L }
        }
        return if (known.isEmpty()) null else known.sum()
    }
}
