package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity

/**
 * Who has paid their share back on one entry you paid for, and marking or unmarking it. The same record Settle up
 * reads, so a bill split, Settle up and the trip all agree on who still owes.
 */
object SplitPaid {

    private fun shares(tx: TransactionEntity) = TripSettlementEngine.initialMemberShares(
        tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy,
    )

    private fun left(tx: TransactionEntity) = TripSettlementEngine.remainingMemberShares(
        tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, tx.tripSplitShares, tx.tripPaidBy, tx.tripSettledShares,
    )

    /** Names on [tx] whose whole share is paid back. */
    fun paidOn(tx: TransactionEntity): Set<String> {
        val owing = left(tx).keys
        return shares(tx).keys.filter { k -> owing.none { it.equals(k, ignoreCase = true) } }.toSet()
    }

    /** True when [person] (any case) has paid all of their share on [tx]. */
    fun hasPaid(tx: TransactionEntity, person: String): Boolean = paidOn(tx).any { it.equals(person.trim(), ignoreCase = true) }

    /**
     * [tx] with [person]'s whole remaining share paid back ([paid] true), or with what they paid put back ([paid]
     * false). Null when there's nothing to change.
     */
    fun mark(tx: TransactionEntity, person: String, paid: Boolean): TransactionEntity? {
        val name = person.trim()
        if (name.isEmpty()) return null
        if (!paid) return TripSettlementEngine.revertMemberSettlement(tx, name)
        val owing = left(tx)
        val key = owing.keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: return null
        return TripSettlementEngine.applySettlementAllocation(
            listOf(tx), key, owing.getValue(key), requireTripTag = !tx.tripTag.isNullOrBlank(),
        ).updatedTransactions.firstOrNull()
    }
}
