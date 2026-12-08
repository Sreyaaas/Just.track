package com.justtrack.app.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** A settle-up entry that adds itself every month, like your half of the Wi-Fi. */
@Serializable
data class RecurringIou(
    val id: Long,
    val friend: String,
    val amountMinor: Long,
    val currency: String,
    /** True when the friend owes you; false when you owe them. */
    val theyOweMe: Boolean,
    val note: String = "",
    /** Day of the month it's added on; short months use their last day. */
    val dayOfMonth: Int,
    /** The last month an entry was added for, as "2026-12". */
    val lastAddedMonth: String? = null,
)

object RecurringIous {
    private const val MAX_CATCH_UP_MONTHS = 12
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * The dates entries are owed for, oldest first: one per month after the last one added, up to
     * today. A phone that was off for a while catches up, but never more than a year at once.
     */
    fun dueDates(rule: RecurringIou, today: LocalDate): List<LocalDate> {
        val thisMonth = YearMonth.from(today)
        val first = rule.lastAddedMonth
            ?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
            ?.plusMonths(1)
            ?: thisMonth
        return generateSequence(maxOf(first, thisMonth.minusMonths(MAX_CATCH_UP_MONTHS - 1L))) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(thisMonth) }
            .map { it.atDay(rule.dayOfMonth.coerceIn(1, it.lengthOfMonth())) }
            .filter { !it.isAfter(today) }
            .toList()
    }

    fun ordinal(day: Int): String = when {
        day in 11..13 -> "${day}th"
        day % 10 == 1 -> "${day}st"
        day % 10 == 2 -> "${day}nd"
        day % 10 == 3 -> "${day}rd"
        else -> "${day}th"
    }

    fun encode(rules: List<RecurringIou>): String = json.encodeToString(ListSerializer(RecurringIou.serializer()), rules)

    fun decode(raw: String?): List<RecurringIou> =
        raw?.let { runCatching { json.decodeFromString(ListSerializer(RecurringIou.serializer()), it) }.getOrNull() }.orEmpty()
}
