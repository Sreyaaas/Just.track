package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * The deep dive under Spend analysis: where the money went app by app and shop by shop, how often and how much each
 * time, what's up or down on the period before, and the peaks: the biggest day and week, the time of day, the
 * no-spend days. Only your share of anything split counts, as everywhere else.
 */
object SpendDeepDive {

    /** One app, shop or account, with what went through it. */
    data class Place(
        val key: String,
        val totalMinor: Long,
        val count: Int,
        val averageMinor: Long,
        val biggestMinor: Long,
        val lastDay: Long,
        /** The day of the week it's used most, when there's enough to say. */
        val usualDay: DayOfWeek?,
        /** Its share of everything spent in the period, 0–100. */
        val percent: Int,
        /** What went through it in the period before, for the change. */
        val beforeMinor: Long,
        val topCategory: String?,
    ) {
        /** Percent up (+) or down (−) on before; null when there was nothing before. */
        val changePercent: Int? get() = if (beforeMinor <= 0L) null else (((totalMinor - beforeMinor) * 100) / beforeMinor).toInt()
    }

    /**
     * Totals by [keyOf] (an app, a shop, an account), biggest first. Rows [keyOf] gives null for are left out.
     * [before] is the period before, for the change.
     */
    fun places(
        current: List<TransactionDetailRow>,
        before: List<TransactionDetailRow>,
        keyOf: (TransactionDetailRow) -> String?,
    ): List<Place> {
        val all = current.sumOf { it.mySpendMinor }.coerceAtLeast(1L)
        val earlier = before.groupBy(keyOf).mapValues { (_, rows) -> rows.sumOf { it.mySpendMinor } }
        return current.groupBy(keyOf).mapNotNull { (key, rows) ->
            if (key == null) return@mapNotNull null
            val spends = rows.map { it.mySpendMinor }.filter { it > 0L }
            if (spends.isEmpty()) return@mapNotNull null
            val total = spends.sum()
            val days = rows.groupingBy { LocalDate.fromEpochDays(it.dateEpochDay.toInt()).dayOfWeek }.eachCount()
            val usual = days.maxByOrNull { it.value }?.takeIf { rows.size >= 3 && it.value >= 2 && days.values.count { n -> n == it.value } == 1 }?.key
            Place(
                key = key,
                totalMinor = total,
                count = spends.size,
                averageMinor = total / spends.size,
                biggestMinor = spends.max(),
                lastDay = rows.maxOf { it.dateEpochDay },
                usualDay = usual,
                percent = ((total * 100) / all).toInt(),
                beforeMinor = earlier[key] ?: 0L,
                topCategory = rows.groupBy { it.categoryName }.maxByOrNull { (_, r) -> r.sumOf { it.mySpendMinor } }?.key,
            )
        }.sortedByDescending { it.totalMinor }
    }

    /** How it was bought: through an app, in a shop, or not said. */
    enum class Channel(val label: String) { ONLINE("Online"), IN_STORE("In a shop or on the go"), UNSAID("Not marked") }

    data class ChannelShare(val channel: Channel, val totalMinor: Long, val count: Int, val percent: Int)

    fun channels(current: List<TransactionDetailRow>, channelOf: (TransactionDetailRow) -> Channel): List<ChannelShare> {
        val all = current.sumOf { it.mySpendMinor }.coerceAtLeast(1L)
        return Channel.entries.map { c ->
            val rows = current.filter { channelOf(it) == c && it.mySpendMinor > 0L }
            val total = rows.sumOf { it.mySpendMinor }
            ChannelShare(c, total, rows.size, ((total * 100) / all).toInt())
        }.filter { it.totalMinor > 0L }
    }

    /** Times of day, from when an entry was added: only entries added on the day they happened, so it's the real time. */
    enum class TimeOfDay(val label: String, val from: Int, val until: Int) {
        MORNING("Morning", 5, 12), AFTERNOON("Afternoon", 12, 17), EVENING("Evening", 17, 21), NIGHT("Night", 21, 29),
    }

    data class TimeShare(val time: TimeOfDay, val totalMinor: Long, val count: Int)

    fun timesOfDay(current: List<TransactionDetailRow>, zone: TimeZone): List<TimeShare> {
        val sameDay = current.mapNotNull { tx ->
            val at = Instant.fromEpochMilliseconds(tx.createdAtMillis).toLocalDateTime(zone)
            if (at.date.toEpochDays().toLong() != tx.dateEpochDay || tx.mySpendMinor <= 0L) null
            else {
                val h = at.hour.let { if (it < 5) it + 24 else it }
                TimeOfDay.entries.first { h >= it.from && h < it.until } to tx.mySpendMinor
            }
        }
        if (sameDay.size < 5) return emptyList()
        return TimeOfDay.entries.map { t -> sameDay.filter { it.first == t }.let { TimeShare(t, it.sumOf { p -> p.second }, it.size) } }
    }

    data class Peak(val label: String, val totalMinor: Long, val count: Int, val day: Long)

    data class Peaks(
        /** The day the most went out, and on what. */
        val day: Peak?,
        val dayTop: List<TransactionDetailRow>,
        /** The 7 days in a row (Monday to Sunday) that cost the most. */
        val week: Peak?,
        /** Days with nothing spent, out of the days counted. */
        val noSpendDays: Int,
        val countedDays: Int,
        /** The longest run of days without spending, and of days spending something. */
        val longestNoSpend: Int,
        val longestSpending: Int,
        /** Most entries on one day. */
        val busiestDay: Peak?,
    )

    fun peaks(current: List<TransactionDetailRow>, start: LocalDate, end: LocalDate): Peaks {
        val byDay = current.filter { it.mySpendMinor > 0L }.groupBy { it.dateEpochDay }
        val totals = byDay.mapValues { (_, r) -> r.sumOf { it.mySpendMinor } }
        val peakDay = totals.maxByOrNull { it.value }
        val weeks = totals.entries.groupBy { e ->
            val d = LocalDate.fromEpochDays(e.key.toInt())
            e.key - (d.dayOfWeek.ordinal) // Monday of its week
        }.mapValues { (_, e) -> e.sumOf { it.value } }
        val peakWeek = weeks.maxByOrNull { it.value }
        val first = start.toEpochDays().toLong()
        val last = end.toEpochDays().toLong()
        var noSpend = 0; var runNo = 0; var runYes = 0; var bestNo = 0; var bestYes = 0
        for (d in first..last) {
            if ((totals[d] ?: 0L) > 0L) { runYes++; runNo = 0 } else { noSpend++; runNo++; runYes = 0 }
            bestNo = maxOf(bestNo, runNo); bestYes = maxOf(bestYes, runYes)
        }
        val busiest = byDay.maxByOrNull { it.value.size }?.takeIf { it.value.size >= 3 }
        return Peaks(
            day = peakDay?.let { Peak("", it.value, byDay.getValue(it.key).size, it.key) },
            dayTop = peakDay?.let { byDay.getValue(it.key).sortedByDescending { r -> r.mySpendMinor }.take(3) }.orEmpty(),
            week = peakWeek?.takeIf { weeks.size > 1 }?.let { Peak("", it.value, 0, it.key) },
            noSpendDays = noSpend,
            countedDays = (last - first + 1).toInt().coerceAtLeast(0),
            longestNoSpend = bestNo,
            longestSpending = bestYes,
            busiestDay = busiest?.let { Peak("", it.value.sumOf { r -> r.mySpendMinor }, it.value.size, it.key) },
        )
    }
}
