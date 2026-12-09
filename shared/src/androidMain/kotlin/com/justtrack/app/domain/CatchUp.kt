package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Notices quiet stretches with nothing logged and suggests the expenses you usually log. */
object CatchUp {
    const val QUIET_DAYS = 3
    private const val DAY_MILLIS = 24L * 60 * 60 * 1000
    private const val LOOKBACK_DAYS = 90L
    private const val MIN_TIMES = 3

    /**
     * True once [QUIET_DAYS] have passed since anything was logged, and only once per quiet
     * stretch: after a nudge, the next one waits until something new is logged and goes quiet again.
     */
    fun shouldNudge(lastLoggedMillis: Long?, lastNudgedMillis: Long, nowMillis: Long): Boolean {
        if (lastLoggedMillis == null) return false
        if (nowMillis - lastLoggedMillis < QUIET_DAYS * DAY_MILLIS) return false
        return lastNudgedMillis < lastLoggedMillis
    }

    /** The days since the last entry was logged, up to and including today, at most [max]. */
    fun blankDays(lastLoggedMillis: Long?, today: LocalDate, zone: ZoneId = ZoneId.systemDefault(), max: Int = 7): List<LocalDate> {
        val lastDay = lastLoggedMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: today.minusDays(QUIET_DAYS.toLong())
        if (!lastDay.isBefore(today)) return emptyList()
        val first = maxOf(lastDay.plusDays(1), today.minusDays(max - 1L))
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.toList()
    }

    data class Regular(
        val name: String,
        val categoryId: Long?,
        val categoryName: String?,
        val amountMinor: Long,
        val currency: String,
        val times: Int,
    )

    /**
     * Plain expenses logged at least [MIN_TIMES] times in the last 90 days, grouped by note,
     * most frequent first. The amount is the middle of what was paid; the category the usual one.
     */
    fun regulars(rows: List<TransactionDetailRow>, today: LocalDate, limit: Int = 8): List<Regular> {
        val since = today.minusDays(LOOKBACK_DAYS).toEpochDay()
        return rows
            .asSequence()
            .filter {
                it.type == TransactionType.EXPENSE &&
                    it.dateEpochDay >= since &&
                    it.amountMinor > 0L &&
                    it.description.isNotBlank() &&
                    it.tripTag.isNullOrBlank() &&
                    it.tripPaidBy.isNullOrBlank() &&
                    it.tripSplitWith.isNullOrBlank()
            }
            .groupBy { it.description.trim().lowercase() }
            .values
            .filter { it.size >= MIN_TIMES }
            .map { group ->
                val latest = group.maxWith(compareBy<TransactionDetailRow> { it.dateEpochDay }.thenBy { it.createdAtMillis })
                val amounts = group.map { it.amountMinor }.sorted()
                val usualCategory = group.groupingBy { it.categoryId }.eachCount().maxByOrNull { it.value }?.key
                Regular(
                    name = latest.description.trim(),
                    categoryId = usualCategory,
                    categoryName = group.firstOrNull { it.categoryId == usualCategory }?.categoryName,
                    amountMinor = amounts[amounts.size / 2],
                    currency = latest.currency,
                    times = group.size,
                )
            }
            .sortedWith(compareByDescending<Regular> { it.times }.thenBy { it.name.lowercase() })
            .take(limit)
    }
}
