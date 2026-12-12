package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/**
 * For a credit card: the split bills on it since you last paid it, who has paid back their share
 * and who hasn't. Friends' money lands in your bank, so this says how much of what you owe the
 * card they've covered, how much is still to come and how much is yours.
 */
object CardPayoff {
    data class Share(val person: String, val shareMinor: Long, val paidMinor: Long, val toCard: Boolean) {
        val leftMinor: Long get() = shareMinor - paidMinor
    }

    data class Bill(val row: TransactionDetailRow, val totalMinor: Long, val shares: List<Share>)

    data class Summary(
        val bills: List<Bill>,
        /** Paid back into your own accounts: card money sitting in your bank. */
        val backInBankMinor: Long,
        /** Still owed to you by friends for these bills. */
        val waitingMinor: Long,
        /** The card's last payment day, or null if never paid. */
        val sinceEpochDay: Long?,
    ) {
        /** Of [owedMinor] on the card, what's left for you once friends have paid. */
        fun yoursMinor(owedMinor: Long): Long = (owedMinor - backInBankMinor - waitingMinor).coerceAtLeast(0L)
    }

    fun of(cardAccountId: Long, rows: List<TransactionDetailRow>): Summary {
        val lastPay = rows.filter { it.type == TransactionType.TRANSFER && it.transferAccountId == cardAccountId }
            .maxWithOrNull(compareBy<TransactionDetailRow> { it.dateEpochDay }.thenBy { it.createdAtMillis })
        val bills = rows.asSequence()
            .filter { it.accountId == cardAccountId && it.type == TransactionType.EXPENSE && it.tripPaidBy.isNullOrBlank() }
            .filter { lastPay == null || it.dateEpochDay > lastPay.dateEpochDay || (it.dateEpochDay == lastPay.dateEpochDay && it.createdAtMillis > lastPay.createdAtMillis) }
            .mapNotNull { row ->
                val initial = TripSettlementEngine.initialMemberShares(row.type, row.tripOwedMinor, row.tripSettledMinor, row.tripSplitWith, row.tripSplitShares, row.tripPaidBy)
                if (initial.isEmpty()) return@mapNotNull null
                val left = TripSettlementEngine.remainingMemberShares(row.type, row.tripOwedMinor, row.tripSettledMinor, row.tripSplitWith, row.tripSplitShares, row.tripPaidBy, row.tripSettledShares)
                val toCard = row.paybackAccountId == cardAccountId
                val shares = initial.map { (person, share) ->
                    val l = left.entries.firstOrNull { it.key.equals(person, ignoreCase = true) }?.value ?: 0L
                    Share(person, share, (share - l).coerceAtLeast(0L), toCard)
                }
                Bill(row, row.amountMinor + row.tripSettledMinor, shares)
            }
            .sortedByDescending { it.row.dateEpochDay }
            .toList()
        val shares = bills.flatMap { it.shares }
        return Summary(
            bills = bills,
            backInBankMinor = shares.filter { !it.toCard }.sumOf { it.paidMinor },
            waitingMinor = shares.sumOf { it.leftMinor },
            sinceEpochDay = lastPay?.dateEpochDay,
        )
    }
}
