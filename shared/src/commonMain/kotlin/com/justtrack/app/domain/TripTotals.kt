package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.data.local.TripPaymentEntity

/** Your part of a trip entry, whoever paid it. The same before and after friends pay you back. */
val TransactionDetailRow.tripShareMinor: Long
    get() = when {
        type != TransactionType.EXPENSE -> amountMinor
        !tripPaidBy.isNullOrBlank() -> tripOwedMinor.coerceIn(0L, amountMinor.coerceAtLeast(0L))
        else -> (amountMinor - tripOwedMinor).coerceAtLeast(0L)
    }

/** The whole bill, with what friends have already paid back on it. */
val TransactionDetailRow.tripBillMinor: Long
    get() = if (type == TransactionType.EXPENSE && tripPaidBy.isNullOrBlank()) amountMinor + tripSettledMinor else amountMinor

/** The three numbers that say how a trip stands. [owedToYouMinor] is what you get back once everything is counted. */
data class TripTotals(val spentMinor: Long, val yourShareMinor: Long, val owedToYouMinor: Long) {
    companion object {
        /** [entries] are the ones tagged with the trip. */
        fun of(entries: List<TransactionDetailRow>, payments: List<TripPaymentEntity> = emptyList()): TripTotals {
            val expenses = entries.filter { it.type == TransactionType.EXPENSE }
            val owed = TripGroup.of(emptyList(), entries, payments).you.netMinor
            val yours = expenses.sumOf { it.tripShareMinor }
            return TripTotals(expenses.sumOf { it.amountMinor }, yours, owed.coerceAtLeast(0L))
        }
    }
}
