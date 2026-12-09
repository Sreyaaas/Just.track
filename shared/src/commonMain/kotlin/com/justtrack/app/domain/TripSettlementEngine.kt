package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.data.local.TransactionType

data class SettlementAllocationResult(
    val updatedTransactions: List<TransactionEntity>,
    val appliedMinor: Long,
    val unappliedMinor: Long,
)

object TripSettlementEngine {

    /**
     * Returns each split member's initial owed share (before any settlements) for an expense
     * that YOU paid (`tripPaidBy == null`).
     *
     * If `tripSplitShares` is already populated, it is treated as the immutable source of truth
     * for initial shares. For legacy rows where `tripSplitShares` was null, equal shares are
     * reconstructed from `(tripOwedMinor + tripSettledMinor)` across `tripSplitWith`.
     */
    fun initialMemberShares(
        type: TransactionType,
        tripOwedMinor: Long,
        tripSettledMinor: Long,
        tripSplitWith: String?,
        tripSplitShares: String?,
        tripPaidBy: String?,
    ): Map<String, Long> {
        if (type != TransactionType.EXPENSE || !tripPaidBy.isNullOrBlank()) {
            return emptyMap()
        }
        val explicit = TripSplitCodec.decodeShares(tripSplitShares)
        if (explicit.isNotEmpty()) {
            return explicit
        }
        val splitList = parseSplitMembers(tripSplitWith)
        val grossOwed = (tripOwedMinor + tripSettledMinor).coerceAtLeast(0L)
        if (splitList.isEmpty() || grossOwed <= 0L) {
            return emptyMap()
        }
        val perPerson = grossOwed / splitList.size
        val rem = grossOwed % splitList.size
        val result = linkedMapOf<String, Long>()
        splitList.forEachIndexed { idx, member ->
            val share = perPerson + if (idx == 0) rem else 0L
            if (share > 0L) {
                result[member] = share
            }
        }
        return result
    }

    fun settledMemberShares(tripSettledShares: String?): Map<String, Long> =
        TripSplitCodec.decodeShares(tripSettledShares)

    fun remainingMemberShares(
        type: TransactionType,
        tripOwedMinor: Long,
        tripSettledMinor: Long,
        tripSplitWith: String?,
        tripSplitShares: String?,
        tripPaidBy: String?,
        tripSettledShares: String?,
    ): Map<String, Long> {
        val initial = initialMemberShares(
            type = type,
            tripOwedMinor = tripOwedMinor,
            tripSettledMinor = tripSettledMinor,
            tripSplitWith = tripSplitWith,
            tripSplitShares = tripSplitShares,
            tripPaidBy = tripPaidBy,
        )
        if (initial.isEmpty()) return emptyMap()
        val settled = settledMemberShares(tripSettledShares)
        val remaining = linkedMapOf<String, Long>()
        initial.forEach { (member, initialShare) ->
            val paidBack = settled.entries
                .firstOrNull { it.key.equals(member, ignoreCase = true) }
                ?.value ?: 0L
            val left = (initialShare - paidBack).coerceAtLeast(0L)
            if (left > 0L) {
                remaining[member] = left
            }
        }
        return remaining
    }

    /**
     * Applies [settleAmountMinor] paid back by [memberName] across unsettled trip expenses (FIFO),
     * reducing each expense's `amountMinor` and `tripOwedMinor` directly instead of creating a
     * separate green `INCOME` transaction.
     */
    fun applySettlementAllocation(
        tripExpenses: List<TransactionEntity>,
        memberName: String,
        settleAmountMinor: Long,
        requireTripTag: Boolean = true,
    ): SettlementAllocationResult {
        val cleanMember = memberName.trim()
        if (cleanMember.isEmpty() || settleAmountMinor <= 0L) {
            return SettlementAllocationResult(emptyList(), 0L, settleAmountMinor.coerceAtLeast(0L))
        }

        val ordered = tripExpenses
            .filter {
                it.type == TransactionType.EXPENSE &&
                    (if (requireTripTag) !it.tripTag.isNullOrBlank() else it.tripTag.isNullOrBlank()) &&
                    it.tripPaidBy.isNullOrBlank()
            }
            .sortedWith(
                compareBy<TransactionEntity> { it.dateEpochDay }
                    .thenBy { it.createdAtMillis }
                    .thenBy { it.id },
            )

        var remainingToApply = settleAmountMinor
        val updated = mutableListOf<TransactionEntity>()

        for (tx in ordered) {
            if (remainingToApply <= 0L) break

            val initial = initialMemberShares(
                type = tx.type,
                tripOwedMinor = tx.tripOwedMinor,
                tripSettledMinor = tx.tripSettledMinor,
                tripSplitWith = tx.tripSplitWith,
                tripSplitShares = tx.tripSplitShares,
                tripPaidBy = tx.tripPaidBy,
            )
            val canonicalKey = initial.keys.firstOrNull { it.equals(cleanMember, ignoreCase = true) }
                ?: continue
            val initialShare = initial[canonicalKey] ?: 0L

            val settledMap = settledMemberShares(tx.tripSettledShares).toMutableMap()
            val existingSettledKey = settledMap.keys.firstOrNull { it.equals(canonicalKey, ignoreCase = true) }
            val alreadySettled = existingSettledKey?.let { settledMap[it] } ?: 0L

            val memberRemaining = (initialShare - alreadySettled).coerceAtLeast(0L)
            if (memberRemaining <= 0L) continue

            val take = minOf(remainingToApply, memberRemaining, tx.amountMinor)
            if (take <= 0L) continue

            if (existingSettledKey != null && existingSettledKey != canonicalKey) {
                settledMap.remove(existingSettledKey)
            }
            settledMap[canonicalKey] = alreadySettled + take

            val lockedInitialShares = tx.tripSplitShares?.takeIf { it.isNotBlank() }
                ?: TripSplitCodec.encodeShares(initial)

            val newSettledMinor = tx.tripSettledMinor + take
            val newAmountMinor = (tx.amountMinor - take).coerceAtLeast(0L)
            val newOwedMinor = (tx.tripOwedMinor - take).coerceAtLeast(0L)

            updated.add(
                tx.copy(
                    amountMinor = newAmountMinor,
                    tripOwedMinor = newOwedMinor,
                    tripSplitShares = lockedInitialShares,
                    tripSettledMinor = newSettledMinor,
                    tripSettledShares = TripSplitCodec.encodeShares(settledMap),
                ),
            )
            remainingToApply -= take
        }

        val applied = settleAmountMinor - remainingToApply
        return SettlementAllocationResult(
            updatedTransactions = updated,
            appliedMinor = applied,
            unappliedMinor = remainingToApply,
        )
    }

    /**
     * Reverts any settled amount for [memberName] on [tx], restoring `amountMinor`,
     * `tripOwedMinor`, `tripSettledMinor`, and `tripSettledShares` back to pre-settled values.
     * Returns null if [memberName] has no settled amount on [tx].
     */
    fun revertMemberSettlement(
        tx: TransactionEntity,
        memberName: String,
    ): TransactionEntity? {
        val cleanMember = memberName.trim()
        if (cleanMember.isEmpty() || tx.tripSettledMinor <= 0L) return null

        val settledMap = settledMemberShares(tx.tripSettledShares).toMutableMap()
        val existingKey = settledMap.keys.firstOrNull { it.equals(cleanMember, ignoreCase = true) }
            ?: return null
        val settledAmt = settledMap.remove(existingKey) ?: return null
        if (settledAmt <= 0L) return null

        return tx.copy(
            amountMinor = tx.amountMinor + settledAmt,
            tripOwedMinor = tx.tripOwedMinor + settledAmt,
            tripSettledMinor = (tx.tripSettledMinor - settledAmt).coerceAtLeast(0L),
            tripSettledShares = TripSplitCodec.encodeShares(settledMap),
        )
    }

    private fun parseSplitMembers(raw: String?): List<String> =
        raw?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinctBy { it.lowercase() }
            .orEmpty()
}
