package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.TransactionType

/**
 * A gift you buy and friends chip in for. It's stored as one expense split between them, the same
 * way settle-up already records "paid for friends", so who owes what, reminders and payment
 * requests all work as usual. The note marks it as a pool.
 */
data class GiftPool(
    val transactionId: Long,
    val name: String,
    val totalMinor: Long,
    val currency: String,
    val dateEpochDay: Long,
    val members: List<Member>,
) {
    data class Member(val name: String, val shareMinor: Long, val paidMinor: Long) {
        val leftMinor: Long get() = (shareMinor - paidMinor).coerceAtLeast(0L)
        val paid: Boolean get() = leftMinor == 0L
    }

    val collectedMinor: Long get() = members.sumOf { minOf(it.paidMinor, it.shareMinor) }
    val owedMinor: Long get() = members.sumOf { it.shareMinor }
    val complete: Boolean get() = members.all { it.paid }

    companion object {
        const val PREFIX = "Gift pool · "

        fun note(name: String): String = PREFIX + name.trim()

        /**
         * Splits [totalMinor] evenly between [friends], and you when [includeMe]. Any paise that
         * don't divide evenly are yours, or the first friends' when you aren't in it.
         */
        fun split(totalMinor: Long, friends: List<String>, includeMe: Boolean): Map<String, Long> {
            val names = friends.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            val people = names.size + if (includeMe) 1 else 0
            if (names.isEmpty() || totalMinor <= 0L) return emptyMap()
            val each = totalMinor / people
            var extra = if (includeMe) 0L else totalMinor - each * people
            return names.associateWith { _ -> each + if (extra > 0L) 1L.also { extra-- } else 0L }
        }

        fun fromRow(row: TransactionDetailRow): GiftPool? {
            if (row.type != TransactionType.EXPENSE || !row.tripTag.isNullOrBlank() || !row.tripPaidBy.isNullOrBlank()) return null
            if (!row.description.startsWith(PREFIX)) return null
            val shares = TripSettlementEngine.initialMemberShares(
                type = row.type,
                tripOwedMinor = row.tripOwedMinor,
                tripSettledMinor = row.tripSettledMinor,
                tripSplitWith = row.tripSplitWith,
                tripSplitShares = row.tripSplitShares,
                tripPaidBy = row.tripPaidBy,
            )
            if (shares.isEmpty()) return null
            val settled = TripSettlementEngine.settledMemberShares(row.tripSettledShares)
            return GiftPool(
                transactionId = row.id,
                name = row.description.removePrefix(PREFIX).trim(),
                totalMinor = row.amountMinor + row.tripSettledMinor,
                currency = row.currency,
                dateEpochDay = row.dateEpochDay,
                members = shares.map { (name, share) ->
                    Member(name, share, settled.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value ?: 0L)
                },
            )
        }
    }
}
