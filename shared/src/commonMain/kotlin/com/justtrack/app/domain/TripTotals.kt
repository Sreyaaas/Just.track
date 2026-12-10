package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripPaymentEntity

/** The three numbers that say how a trip stands. [owedToYouMinor] is what you get back once everything is counted. */
data class TripTotals(val spentMinor: Long, val yourShareMinor: Long, val owedToYouMinor: Long) {
    companion object {
        /** [entries] are the ones tagged with the trip. */
        fun of(entries: List<TransactionDetailRow>, payments: List<TripPaymentEntity> = emptyList()): TripTotals {
            val expenses = entries.filter { it.type == TransactionType.EXPENSE }
            val owed = TripGroup.of(emptyList(), entries, payments).you.netMinor
            val yours = expenses.sumOf { tx ->
                if (!tx.tripPaidBy.isNullOrBlank()) {
                    tx.tripOwedMinor.coerceIn(0L, tx.amountMinor)
                } else {
                    (tx.amountMinor - tx.tripOwedMinor.coerceAtMost(tx.amountMinor)).coerceAtLeast(0L)
                }
            }
            return TripTotals(expenses.sumOf { it.amountMinor }, yours, owed.coerceAtLeast(0L))
        }
    }
}
