package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType

/**
 * A friend's money you're holding. You bought something for Ravi, he paid you back, then the order was cancelled and
 * the refund came to you: his ₹1,000 is still with you. It's kept as an entry of its own, in the account his payback
 * went to, marked [VIA]. It isn't income and isn't spending; in Settle up it shows as money of his that's with you.
 *
 * The next thing you buy for him uses it first, so he only owes the difference; or you give it back from Settle up.
 */
object HeldMoney {
    const val VIA = "held"

    fun isHeld(type: TransactionType, via: String?): Boolean = type == TransactionType.INCOME && via == VIA

    /** [tx] after the refund, what was taken off, and each friend's payback that no longer has anything to pay for. */
    data class Refund(val tx: TransactionEntity, val appliedMinor: Long, val held: Map<String, Long>)

    /**
     * Takes [amountMinor] off an expense. A bill you paid counts its paybacks too, so an order a friend has paid you
     * back for in full can still be refunded. Each share shrinks alike; whatever a friend paid beyond their new share
     * comes off the payback and is theirs, in [Refund.held].
     */
    fun refund(tx: TransactionEntity, amountMinor: Long): Refund? {
        if (tx.type != TransactionType.EXPENSE) return null
        val youPaid = tx.tripPaidBy.isNullOrBlank()
        val wholeBefore = tx.amountMinor + if (youPaid) tx.tripSettledMinor else 0L
        val back = amountMinor.coerceAtMost(wholeBefore)
        if (back <= 0L) return null
        val wholeAfter = wholeBefore - back
        val storedShares = TripSplitCodec.decodeShares(tx.tripSplitShares)
        val oldShares = storedShares.ifEmpty {
            if (youPaid) TripSettlementEngine.initialMemberShares(tx.type, tx.tripOwedMinor, tx.tripSettledMinor, tx.tripSplitWith, null, tx.tripPaidBy) else emptyMap()
        }
        val newShares = if (oldShares.isEmpty()) emptyMap() else {
            val names = oldShares.keys.toList()
            val parts = names.map { MulDiv.of(oldShares.getValue(it), wholeAfter, wholeBefore) }.toMutableList()
            // Odd paise go to the biggest share, so the shares add up to their whole, shrunk alike.
            val target = MulDiv.of(oldShares.values.sum(), wholeAfter, wholeBefore)
            if (parts.isNotEmpty()) { val big = parts.indices.maxBy { parts[it] }; parts[big] += target - parts.sum() }
            names.zip(parts).toMap()
        }
        val settled = TripSettlementEngine.settledMemberShares(tx.tripSettledShares)
        val held = if (!youPaid) emptyMap() else settled.mapNotNull { (name, paid) ->
            val share = newShares.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value ?: 0L
            (paid - share).takeIf { it > 0L }?.let { name to it }
        }.toMap()
        val heldTotal = held.values.sum()
        val settledAfter = settled.mapValues { (name, paid) -> paid - (held[name] ?: 0L) }.filterValues { it > 0L }
        val settledMinor = (tx.tripSettledMinor - heldTotal).coerceAtLeast(0L)
        val settledText = if (tx.tripSettledShares.isNullOrBlank()) tx.tripSettledShares else TripSplitCodec.encodeShares(settledAfter)
        val sharesText = if (storedShares.isEmpty()) tx.tripSplitShares else TripSplitCodec.encodeShares(newShares)
        val owed = when {
            tx.tripOwedMinor <= 0L && tx.tripSettledMinor <= 0L -> tx.tripOwedMinor
            storedShares.isNotEmpty() && youPaid -> TripSettlementEngine.remainingMemberShares(
                type = tx.type, tripOwedMinor = 0L, tripSettledMinor = settledMinor, tripSplitWith = tx.tripSplitWith,
                tripSplitShares = sharesText, tripPaidBy = tx.tripPaidBy, tripSettledShares = settledText,
            ).values.sum()
            youPaid -> (newShares.values.sum() - settledMinor).coerceAtLeast(0L)
            else -> (MulDiv.of(tx.tripOwedMinor, wholeAfter, wholeBefore)).coerceAtLeast(0L)
        }
        val updated = tx.copy(
            amountMinor = (tx.amountMinor - back + heldTotal).coerceAtLeast(0L),
            tripOwedMinor = owed,
            tripSplitShares = sharesText,
            tripSettledMinor = settledMinor,
            tripSettledShares = settledText,
        )
        return Refund(updated, back, held)
    }

    /** [tx] with held money put towards it, each held entry as it is after (at nothing when used up), and how much of whose. */
    data class Use(val tx: TransactionEntity, val heldAfter: List<TransactionEntity>, val used: Map<String, Long>)

    /**
     * Puts money you're holding for friends towards a bill you paid for them, oldest first: as if each had paid you
     * back that much, into the account their money is in. Only money in one account is used, since a bill's paybacks
     * go to one account.
     */
    fun use(tx: TransactionEntity, held: List<TransactionEntity>): Use? {
        if (tx.type != TransactionType.EXPENSE || !tx.tripTag.isNullOrBlank() || !tx.tripPaidBy.isNullOrBlank()) return null
        var current = tx
        var account = tx.paybackAccountId
        val changed = mutableListOf<TransactionEntity>()
        val used = linkedMapOf<String, Long>()
        held.filter { isHeld(it.type, it.via) && it.tripTag.isNullOrBlank() && it.amountMinor > 0L && it.currency == tx.currency }
            .sortedWith(compareBy({ it.dateEpochDay }, { it.id }))
            .forEach { h ->
                val name = h.tripSplitWith?.trim()?.takeIf { it.isNotEmpty() && "," !in it } ?: return@forEach
                if (account != null && h.accountId != account) return@forEach
                val result = TripSettlementEngine.applySettlementAllocation(listOf(current), name, h.amountMinor, requireTripTag = false)
                if (result.appliedMinor <= 0L) return@forEach
                current = result.updatedTransactions.single()
                account = h.accountId
                changed += h.copy(amountMinor = h.amountMinor - result.appliedMinor)
                val key = used.keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: name
                used[key] = (used[key] ?: 0L) + result.appliedMinor
            }
        if (used.isEmpty()) return null
        return Use(current.copy(paybackAccountId = account), changed, used)
    }
}
