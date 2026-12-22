package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/** One category in a month's recap, with what it was the month before. */
data class RecapCategory(val name: String, val colorHex: Long?, val amountMinor: Long, val previousMinor: Long)

/**
 * A finished month in a few numbers: what went out and where, the biggest spend, the quiet days, and how it
 * compares with the month before. Amounts are your own share, in [currency].
 */
data class MonthRecap(
    val spentMinor: Long,
    val previousSpentMinor: Long,
    val incomeMinor: Long,
    val entries: Int,
    val noSpendDays: Int,
    val days: Int,
    val top: List<RecapCategory>,
    val biggest: TransactionDetailRow?,
    val busiestDay: Long?,
    val busiestDayMinor: Long,
    val currency: String,
) {
    /** Percent up (positive) or down on the month before; null with nothing to compare. */
    val changePercent: Int? get() =
        if (previousSpentMinor <= 0L) null else (((spentMinor - previousSpentMinor) * 100) / previousSpentMinor).toInt()

    val savedMinor: Long get() = incomeMinor - spentMinor

    companion object {
        /**
         * [start]..[end] is the month, [previousStart]..[previousEnd] the one before (epoch days).
         * Null when nothing was spent in the month.
         */
        fun build(
            rows: List<TransactionDetailRow>,
            start: Long,
            end: Long,
            previousStart: Long,
            previousEnd: Long,
            currency: String,
        ): MonthRecap? {
            fun spends(from: Long, to: Long) = rows.filter {
                it.type == TransactionType.EXPENSE && it.dateEpochDay in from..to && it.isYours && it.mySpendMinor > 0L
            }
            val now = spends(start, end)
            if (now.isEmpty()) return null
            val before = spends(previousStart, previousEnd)
            fun TransactionDetailRow.mine() = mySpendIn(currency)
            val beforeByCat = before.groupBy { it.categoryName ?: "Other" }.mapValues { (_, l) -> l.sumOf { it.mine() } }
            val top = now.groupBy { it.categoryName ?: "Other" }
                .map { (name, l) -> RecapCategory(name, l.first().categoryColorHex, l.sumOf { it.mine() }, beforeByCat[name] ?: 0L) }
                .sortedByDescending { it.amountMinor }
                .take(3)
            val byDay = now.groupBy { it.dateEpochDay }.mapValues { (_, l) -> l.sumOf { it.mine() } }
            val busiest = byDay.maxByOrNull { it.value }
            val income = rows.filter {
                it.type == TransactionType.INCOME && it.dateEpochDay in start..end && it.isYours
            }.sumOf { if (it.currency.equals(currency, true)) it.amountMinor else CurrencyConverter.convertMinor(it.amountMinor, CurrencyConverter.defaultRate(it.currency, currency)) }
            val days = (end - start + 1).toInt()
            return MonthRecap(
                spentMinor = now.sumOf { it.mine() },
                previousSpentMinor = before.sumOf { it.mine() },
                incomeMinor = income,
                entries = now.size,
                noSpendDays = (days - byDay.size).coerceAtLeast(0),
                days = days,
                top = top,
                biggest = now.maxByOrNull { it.mine() },
                busiestDay = busiest?.key,
                busiestDayMinor = busiest?.value ?: 0L,
                currency = currency,
            )
        }
    }
}
