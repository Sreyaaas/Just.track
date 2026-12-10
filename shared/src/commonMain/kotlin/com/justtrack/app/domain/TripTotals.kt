package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/** The three numbers that say how a trip stands. */
data class TripTotals(val spentMinor: Long, val yourShareMinor: Long, val owedToYouMinor: Long) {
    companion object {
        /** [entries] are the ones tagged with the trip. */
        fun of(entries: List<TransactionDetailRow>): TripTotals {
            val expenses = entries.filter { it.type == TransactionType.EXPENSE }
            val owed = expenses
                .filter { it.tripPaidBy.isNullOrBlank() }
                .sumOf { it.tripOwedMinor.coerceAtMost(it.amountMinor) }
            // Older paybacks were logged as income instead of reducing the expense.
            val paidBack = entries.filter { it.type == TransactionType.INCOME && !it.tripSplitWith.isNullOrBlank() }
                .sumOf { if (it.tripOwedMinor > 0L) it.tripOwedMinor else it.amountMinor }
            val yours = expenses.sumOf { tx ->
                if (!tx.tripPaidBy.isNullOrBlank()) {
                    tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                } else {
                    (tx.amountMinor - tx.tripOwedMinor.coerceAtMost(tx.amountMinor)).coerceAtLeast(0L)
                }
            }
            return TripTotals(expenses.sumOf { it.amountMinor }, yours, (owed - paidBack).coerceAtLeast(0L))
        }
    }
}
