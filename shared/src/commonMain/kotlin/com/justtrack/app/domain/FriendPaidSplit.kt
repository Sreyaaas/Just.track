package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/**
 * How a trip bill that a friend paid is shared out. It is stored with your share in tripOwedMinor
 * and everyone else's, the payer's included, in tripSplitShares. Bills saved before that was kept
 * have no shares, and stay that way until someone fills them in.
 */
object FriendPaidSplit {
    /** [others] leaves you out. [leftMinor] is what a custom split has still to assign. */
    data class Plan(val mineMinor: Long, val others: Map<String, Long>, val leftMinor: Long) {
        val valid: Boolean get() = leftMinor == 0L && (mineMinor > 0L || others.isNotEmpty())
    }

    fun plan(
        totalMinor: Long,
        people: List<String>,
        meIn: Boolean,
        mode: TripSplitMode,
        custom: Map<String, Long> = emptyMap(),
        customMineMinor: Long = 0L,
    ): Plan {
        if (totalMinor <= 0L) return Plan(0L, emptyMap(), totalMinor)
        val others = people.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        return when (mode) {
            TripSplitMode.EQUAL -> {
                val (owed, shares) = TripSplitCodec.computeEqualShares(totalMinor, others, includeSelf = meIn)
                val mine = if (meIn) totalMinor - owed else 0L
                Plan(mine, shares.filterValues { it > 0L }, totalMinor - mine - owed)
            }
            TripSplitMode.FULL_FOR_THEM -> Plan(totalMinor, emptyMap(), 0L)
            TripSplitMode.CUSTOM -> {
                val shares = linkedMapOf<String, Long>()
                others.forEach { name ->
                    val amount = custom.entries.firstOrNull { it.key.trim().equals(name, ignoreCase = true) }?.value ?: 0L
                    if (amount > 0L) shares[name] = amount
                }
                val mine = if (meIn) customMineMinor.coerceAtLeast(0L) else 0L
                Plan(mine, shares, totalMinor - mine - shares.values.sum())
            }
        }
    }

    /** The way of splitting that gives the saved shares back, for opening a bill to edit. */
    fun modeOf(amountMinor: Long, mineMinor: Long, shares: Map<String, Long>, payer: String): TripSplitMode {
        if (shares.isEmpty() && mineMinor >= amountMinor) return TripSplitMode.FULL_FOR_THEM
        val people = if (shares.isEmpty()) listOf(payer) else shares.keys.toList()
        val equal = plan(amountMinor, people, meIn = mineMinor > 0L, mode = TripSplitMode.EQUAL)
        val same = equal.mineMinor == mineMinor && (shares.isEmpty() || equal.others == shares)
        return if (same) TripSplitMode.EQUAL else TripSplitMode.CUSTOM
    }

    fun isComplete(amountMinor: Long, mineMinor: Long, tripSplitShares: String?): Boolean =
        mineMinor + TripSplitCodec.decodeShares(tripSplitShares).values.sum() == amountMinor
}

/** A trip bill a friend paid, saved without who else shared it. */
val TransactionDetailRow.needsSharers: Boolean
    get() = type == TransactionType.EXPENSE && !tripTag.isNullOrBlank() && !tripPaidBy.isNullOrBlank() &&
        !FriendPaidSplit.isComplete(amountMinor, tripOwedMinor, tripSplitShares)
